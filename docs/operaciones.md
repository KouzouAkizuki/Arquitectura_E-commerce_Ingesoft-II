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

## 6. Verificación post-despliegue (checklist del operador)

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
