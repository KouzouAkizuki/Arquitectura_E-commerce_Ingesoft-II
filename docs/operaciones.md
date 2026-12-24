# Operaciones y despliegue

Este documento responde: **¿cómo construyo y despliego el stack completo?, ¿qué corre el CI?, ¿cómo recreo o restauro la BD y cómo gestiono releases?**

---

## 1. Build

### 1.1 Backend

```bash
cd backend
mvnw.cmd -DskipTests package   # genera target/shop-0.0.1-SNAPSHOT.jar
```

Incluye Checkstyle (fase `validate`); los tests y el umbral JaCoCo se omiten con `-DskipTests`. El build completo con calidad es `mvnw.cmd -B -ntp verify` (Checkstyle + 207 tests + JaCoCo ramas ≥ 85 % en `service.impl`).

### 1.2 Frontend

```bash
cd frontend
npm ci            # instala dependencias de forma determinista (lockfile)
npm run build     # tsc && vite build -> dist/
```

`npm run build` ejecuta `tsc` antes de Vite: un error de tipos detiene el build. El resultado es estático (carpeta `dist/`) servible por cualquier servidor (en Docker, nginx).

---

## 2. Docker Compose (entorno reproducible)

### 2.1 Arquitectura de servicios

| Servicio | Imagen/Build | Puertos (host→contenedor) | Volumen | Notas |
|----------|--------------|---------------------------|---------|-------|
| `db` | `postgres:15-alpine` | `5432→5432` | `db_data` | BD `shop` / usuario `shop` / password `shop` (solo compose local); healthcheck `pg_isready` |
| `backend` | [`backend/Dockerfile`](../backend/Dockerfile:1) (multi-stage maven → JRE 17, usuario sin privilegios) | `8081→8080` | — | Espera `db` healthy (`depends_on: condition: service_healthy`); variables `DB_URL`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS` ([docker-compose.yml](../docker-compose.yml:31)) |
| `frontend` | [`frontend/Dockerfile`](../frontend/Dockerfile:1) (multi-stage node → nginx 1.27) | `5174→80` | — | Sirve la SPA y proxea `/api/` → `backend:8080` ([nginx.conf](../frontend/nginx.conf:15)); `VITE_API_URL=/api` fijado en el build |

### 2.2 Comandos

```bash
# Levantar todo (construye imágenes la primera vez):
docker compose up --build -d

# Estado y logs:
docker compose ps
docker compose logs backend        # logs del backend (Flyway, arranque)
docker compose logs -f frontend

# Verificación de la API (seed cargado por Flyway):
curl http://localhost:8081/api/products

# Verificación del frontend (SPA vía nginx):
curl -I http://localhost:5174/

# Detener y eliminar contenedores/red (conserva el volumen db_data):
docker compose down

# Detener y BORRAR la BD (volumen db_data): vuelve el seed a estado limpio
docker compose down -v
```

**Resultado verificado (2026-12-23):** `docker compose up --build -d` construyó las imágenes (backend cacheado, frontend rebuilt en ~2.4 s), `db` marcó `Healthy`, y `curl http://localhost:8081/api/products` devolvió los 8 productos del seed. Con volumen nuevo (`down -v`), `GET /api/products/…0105` respondió `"stock": 2` (estado de seed).

### 2.3 Dockerfiles multi-stage

- **Backend** ([backend/Dockerfile](../backend/Dockerfile:5)): stage 1 compila con `maven:3.9-eclipse-temurin-17` (caché de dependencias con `dependency:go-offline` antes de copiar `src`); stage 2 usa `eclipse-temurin:17-jre` y crea el usuario del sistema `app` (**ejecuta sin privilegios**, buena práctica de contenedores).
- **Frontend** ([frontend/Dockerfile](../frontend/Dockerfile:5)): stage 1 construye con `node:20-alpine` fijando `VITE_API_URL=/api` (URL relativa: el navegador llama al mismo origen y nginx proxea); stage 2 sirve con `nginx:1.27-alpine` y el `nginx.conf` del repo.

> El contexto de build es `./backend` y `./frontend` respectivamente; el archivo raíz [`.dockerignore`](../.dockerignore) excluye artefactos.

---

## 3. CI/CD (GitHub Actions)

| Workflow | Triggers | Jobs | Pasos clave |
|----------|----------|------|-------------|
| [`ci.yml`](../.github/workflows/ci.yml:1) | push a `main`/`refactor`; PR a `main` | `backend` y `frontend` con matriz **ubuntu + windows** (fail-fast: false) | Backend: `mvn -B -ntp verify` (JDK 17, cache maven) + artifact JaCoCo. Frontend: `npm ci`, `npm run lint`, `npx tsc --noEmit`, `npx vitest run --coverage`, `npm run build` (Node 20) + artifact coverage |
| [`e2e.yml`](../.github/workflows/e2e.yml:1) | push a `main`/`refactor`; `workflow_dispatch` | `playwright` matriz ubuntu + windows | Instala JDK 17 + Node 20 + `npx playwright install --with-deps chromium`, ejecuta `npm run test:e2e` con `CI: true` (arnés autocontenido 8081/4173); sube `playwright-report` si falla |
| [`codeql.yml`](../.github/workflows/codeql.yml:1) | push a `main`/`refactor`; PR a `main` | `analyze` (java + javascript/typescript) | CodeQL con build manual del backend (`mvn -DskipTests verify`) y análisis de seguridad |

Políticas: `concurrency` con `cancel-in-progress: true` (cancela runs obsoletos de la misma ref); `permissions: contents: read` (mínimo privilegio). El E2E se separó del CI porque tarda ~2-4 min y levanta dos servidores ([comentario en e2e.yml](../.github/workflows/e2e.yml:4)).

**Ramas activas:** `main` (estable) y `refactor` (trabajo); ambas disparan CI, E2E y CodeQL. PRs se hacen contra `main`.

---

## 4. Base de datos

### 4.1 Migraciones (Flyway)

El esquema es **dueño de Flyway** (`ddl-auto: validate` en [application.yml](../backend/src/main/resources/application.yml:30)):

- [`V1__init.sql`](../backend/src/main/resources/db/migration/V1__init.sql): 7 tablas (`users`, `products`, `carts`, `cart_items`, `orders`, `order_items`, `payments`) con enums como `VARCHAR + CHECK` por portabilidad PG/H2.
- [`V2__seed.sql`](../backend/src/main/resources/db/migration/V2__seed.sql): 2 usuarios demo (hashes BCrypt precomputados) + 8 productos con UUIDs `…0101`–`…0108` (seed determinista).

Al arrancar, Flyway aplica lo pendiente; si validas contra una BD con esquema incompatible, el arranque falla (comportamiento deseado: detecta deriva).

### 4.2 Backup y restore (PostgreSQL)

```bash
# Backup lógico de la BD `shop` (perfil postgres):
pg_dump -h localhost -U postgres -d shop -F c -f shop_backup.dump

# Restore en una BD nueva:
createdb -h localhost -U postgres shop_restore
pg_restore -h localhost -U postgres -d shop_restore shop_backup.dump

# Alternativa rápida (solo para restaurar el seed): borrar volumen y re-crear
docker compose down -v && docker compose up -d
```

> En Docker Compose los datos viven en el volumen `db_data`; `docker compose down -v` lo elimina y la siguiente arranque re-ejecuta el seed completo desde cero.

### 4.3 Recreación limpia (E2E de sustentación)

```powershell
powershell -ExecutionPolicy Bypass -File scripts\e2e-checkpoints.ps1 -ResetDb
# Recrea la BD `shop`; luego REINICIA el backend para que Flyway re-migre
# y ejecuta el script sin -ResetDb contra una BD limpia.
```

---

## 5. Releases y tags

El proyecto sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) + Versionado Semántico ([CHANGELOG.md](../CHANGELOG.md:1)):

| Versión | Fecha | Tag | Contenido |
|---------|-------|-----|-----------|
| 1.0.0 | 2026-11-22 | `baseline-pre-audit-fixes` | Línea base inicial auditada |
| 1.1.0 | 2026-12-22 | `v1.1.0` | Remediación F1–F8 (endpoints `checkout/config` y `orders/number`, `USER_NOT_FOUND`, CI/E2E/CodeQL, scripts multiplataforma, correcciones de concurrencia y N+1) |

Procedimiento de release (resumen):

1. Confirmar `mvnw.cmd verify` y `npm run test`/`test:e2e` en verde.
2. Mover `[Unreleased]` del CHANGELOG a `[X.Y.Z] — YYYY-MM-DD` y actualizar las URLs de comparación del pie.
3. Tag anotado `git tag -a vX.Y.Z -m "..."` y push del tag (el CI se dispara en push a `main`; el tag queda como referencia de release).
4. Las capturas de `docs/screenshots/` se regeneran con `scripts/capture-screenshots.cjs` y se actualiza `manifest.json`.

---

## 6. Pipeline de imágenes Docker (GHCR)

### 6.1 Workflows

| Workflow | Disparador | Comportamiento |
|----------|------------|----------------|
| [`release.yml`](../.github/workflows/release.yml) | push de tag `vX.Y.Z[-pre][+build]` | Publica la imagen en GHCR con etiquetas deterministas, attestation, SBOM, escaneo Trivy y verificación de secretos; crea el release de GitHub con las notas del CHANGELOG |
| [`ci-build.yml`](../.github/workflows/ci-build.yml) | push a ramas; PR a `main` | Push: construye **sin publicar**. PR: publica con etiqueta **efímera** `pr-<n>-sha-<corto>` y la elimina al cerrar la PR |

### 6.2 Estrategia de etiquetas (release)

El nombre de la imagen se resuelve **dinámicamente** desde el contexto del
workflow: `ghcr.io/<owner en minúsculas>/<repo en minúsculas>` (sin valores
hardcodeados). Etiquetas generadas por `release.yml`:

| Etiqueta | Condición | Semántica |
|----------|-----------|-----------|
| `<versión>` | siempre | versión limpia del tag, sin prefijo `v` (ej. `1.2.0`) |
| `<major>` | siempre | major flotante; se re-apunta en cada release de esa major |
| `<major>.<minor>` | siempre | major.minor flotante |
| `latest` | solo si **no** es prerelease | nunca en `-rc`/`-beta`/`-alpha` |
| `sha-<corto>` | siempre | inmutable, ligada al SHA del commit → auditoría y rollback |

### 6.3 Validaciones previas (fallan el workflow)

1. **Formato del tag**: debe cumplir `vMAJOR.MINOR.PATCH[-prerelease][+build]`
   (regex estricta en `release.yml`, paso "Validar formato del tag").
2. **Presencia en el CHANGELOG**: la versión debe tener sección propia
   (`## [X.Y.Z] — AAAA-MM-DD`); si no existe, falla.
3. **Orden**: la versión debe ser la **más alta** registrada en el CHANGELOG
   (comparación con `sort -V`); publicar una versión antigua falla.

### 6.4 Extracción del CHANGELOG (notas de release y metadatos)

Mecanismo (idéntico en `validate-tag` y `create-release` de `release.yml`):
una máquina de estados `awk` que:

- localiza el encabezado `## ` cuyo campo de versión coincide con la versión
  del tag, tolerando corchetes opcionales, prefijo `v` opcional y separadores
  de fecha `—`, `–` o `-` (cubre las variantes comunes de Keep a Changelog);
- extrae la sección hasta el siguiente encabezado `## ` o el fin del archivo;
- valida que la extracción no esté vacía (`-s`).

La sección extraída se usa como **cuerpo del release de GitHub**
(`softprops/action-gh-release` con `body_path`) y, vía los `labels`/`build-args`
del build, queda reflejada en las **etiquetas OCI** de la imagen
(`org.opencontainers.image.version`, `.revision`, `.created`, `.url` con la
URL del release).

### 6.5 Escaneo de vulnerabilidades y umbral

- Herramienta: **Trivy** (`aquasecurity/trivy-action@0.28.0`) sobre la imagen
  ya publicada.
- **Umbral aceptable: CRITICAL = 0 y HIGH = 0** (`exit-code: 1`,
  `severity: CRITICAL,HIGH`, `ignore-unfixed: true`).
- Comportamiento ante hallazgos: el job `build-and-publish` **falla** y la
  imagen **no se marca como apta para producción**; el reporte SARIF se sube
  a la pestaña *Security* para triaje (`if: always()`).

### 6.6 Secretos: política y verificación automática

- **Build:** prohibido `COPY`/`ARG` para secretos. Secretos de compilación
  (p. ej. credenciales de un registro externo) se pasan con monturas de
  **BuildKit** (`--secret id=...,src=...` / `secrets:` en build-push-action);
  se montan en `/run/secrets` solo durante el `RUN` que los declara y nunca
  persisten en capas ni en logs.
- **Runtime:** `JWT_SECRET`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`,
  `CORS_ALLOWED_ORIGINS` se inyectan **siempre por variables de entorno** de
  la plataforma (Kubernetes Secret → env; compose `environment`; ECS secrets).
  El backend es fail-fast: sin `JWT_SECRET` ≥ 32 bytes no arranca.
- **Verificación automática post-publicación** (paso "Verificar que la imagen
  no contiene secretos" en ambos workflows):
  1. `docker history` — inspección del historial de capas;
  2. `docker export` + `tar` + `grep` — patrones conocidos de credenciales
     (GitHub PAT, OpenAI, AWS, Slack, claves privadas PEM, JWTs);
  3. `docker inspect` — variables de entorno sensibles en la imagen.

### 6.7 Rollback y recuperación

**Rollback a una versión previa** (usando la etiqueta inmutable `sha-<corto>`):

```bash
# 1) Identificar el SHA corto del commit de la versión buena
#    (aparece en la etiqueta sha-<corto> y en org.opencontainers.image.revision)
docker pull ghcr.io/<owner>/<repo>:sha-abc1234
docker tag ghcr.io/<owner>/<repo>:sha-abc1234 ghcr.io/<owner>/<repo>:rollback

# 2) Re-apuntar las etiquetas flotantes al artefacto bueno
docker pull ghcr.io/<owner>/<repo>:sha-abc1234
docker tag ghcr.io/<owner>/<repo>:sha-abc1234 ghcr.io/<owner>/<repo>:latest
docker tag ghcr.io/<owner>/<repo>:sha-abc1234 ghcr.io/<owner>/<repo>:1   # major
docker tag ghcr.io/<owner>/<repo>:sha-abc1234 ghcr.io/<owner>/<repo>:1.2 # major.minor
docker push ghcr.io/<owner>/<repo>:rollback
docker push ghcr.io/<owner>/<repo>:latest
```

> En GHCR, eliminar/sobrescribir etiquetas requiere permisos de
> administración del paquete (Settings del paquete → Manage Actions access).
> La etiqueta `sha-<corto>` **nunca se sobrescribe**: es el ancla de rollback.

**Si el tag se publica por error:**

1. **Eliminar el tag de Git**: `git push --delete origin vX.Y.Z` (y
   `git tag -d vX.Y.Z` localmente).
2. **Eliminar la versión de GHCR**: Settings del paquete → Versions →
   eliminar la versión correspondiente del digest (o vía API `/users/{owner}/packages/container/{repo}/versions/{id}` con token de administración).
3. **Eliminar el release de GitHub**: desde la UI del release o
   `gh release delete vX.Y.Z --cleanup-tag`.
4. **Revertir etiquetas flotantes**: re-apuntar `latest`/`major`/`major.minor`
   al último artefacto bueno con la técnica del rollback (arriba).
5. **Registrar el incidente** en el CHANGELOG si afectó a consumidores.

### 6.8 Checklist de primera ejecución en un entorno real

- [ ] Verificar que el repositorio existe en GitHub y el paquete GHCR se creó
      (primer push activa la creación automática del paquete).
- [ ] Comprobar permisos del token: el workflow usa `GITHUB_TOKEN` con
      `packages: write`, `contents: write`, `id-token: write`,
      `security-events: write` (bloque `permissions` de `release.yml`).
- [ ] Ejecutar un push de tag de prueba: `git tag v0.0.1-rc.1 && git push origin v0.0.1-rc.1`.
- [ ] Confirmar en la pestaña *Actions* que `validate-tag` pasa (formato +
      CHANGELOG + orden) y que `build-and-publish` termina en verde.
- [ ] Verificar las etiquetas en GHCR: `ghcr.io/<owner>/<repo>:0.0.1-rc.1`,
      `:0`, `:0.0`, `:sha-<corto>` (sin `latest`, por ser prerelease).
- [ ] Verificar el release de GitHub creado con las notas del CHANGELOG.
- [ ] Revisar el escaneo Trivy en la pestaña *Security* (debe estar en 0
      CRITICAL/HIGH o triajado).
- [ ] Ejecutar la verificación de secretos manualmente sobre la imagen:
      `docker history`, `docker export | tar -xO | grep`, `docker inspect`.
- [ ] Probar el rollback con la etiqueta `sha-<corto>` en un entorno de staging.
- [ ] Documentar el procedimiento en el runbook del equipo.

---

## 7. Verificación post-despliegue (checklist del operador)

```bash
# 1. API pública responde con el seed (8 productos):
curl http://localhost:8081/api/products            # o :8080 en local

# 2. Configuración de checkout pública:
curl http://localhost:8081/api/checkout/config      # {"shippingFee":5000.00,"currency":"COP"}

# 3. Login de un usuario del seed:
curl -s -X POST http://localhost:8081/api/auth/login -H "Content-Type: application/json" ^
  -d "{\"email\":\"user@demo.com\",\"password\":\"User123!\"}"

# 4. SPA responde por nginx:
curl -I http://localhost:5174/

# 5. Swagger UI disponible (público):
#    http://localhost:8081/swagger-ui.html
```
