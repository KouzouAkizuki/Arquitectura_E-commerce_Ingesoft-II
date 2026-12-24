# E-commerce simplificado con checkout

> E-commerce full-stack (Spring Boot + React) con carrito, checkout y pago simulado — prueba técnica Ingesoft II.

[![CI](https://github.com/ShryhakAkizuki/Arquitectura_E-commerce_Ingesoft-II/actions/workflows/ci.yml/badge.svg)](https://github.com/ShryhakAkizuki/Arquitectura_E-commerce_Ingesoft-II/actions/workflows/ci.yml)
[![CodeQL](https://github.com/ShryhakAkizuki/Arquitectura_E-commerce_Ingesoft-II/actions/workflows/codeql.yml/badge.svg)](https://github.com/ShryhakAkizuki/Arquitectura_E-commerce_Ingesoft-II/actions/workflows/codeql.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](LICENSE)
![Java 17](https://img.shields.io/badge/Java-17-orange)
![Node 20](https://img.shields.io/badge/Node-20-green)

![Catálogo público con los 8 productos del seed, grilla paginada y buscador](docs/screenshots/01-catalogo.png)
![Checkout confirmado con la orden en estado PAID y número de orden](docs/screenshots/06-checkout-exito.png)
![Panel de órdenes del administrador con filtro por estado](docs/screenshots/12-admin-ordenes.png)

## Ejecución

### A. Docker (recomendado)

Requiere Docker Desktop con Docker Compose.

```bash
docker compose up --build
# Frontend: http://localhost:5174 · API: http://localhost:8081/api
```

### B. Desarrollo local

Requiere JDK 17, Node ≥ 18 y PostgreSQL 15 en `localhost:5432`
(`CREATE DATABASE shop;`; el esquema y el seed los crea Flyway al arrancar).

```bash
npm install
npm run dev   # frontend en http://localhost:5173 · backend en :8080
```

### C. Sin PostgreSQL

Requiere JDK 17 y Node ≥ 18. Usa H2 en memoria con las mismas migraciones.

```bash
npm run backend:h2
```

## Credenciales demo

| Rol | Email | Contraseña |
|-----|-------|------------|
| ADMIN | `admin@demo.com` | `Admin123!` |
| USER | `user@demo.com` | `User123!` |

Para el checkout simulado, cualquier tarjeta se acepta **salvo** las terminadas
en `0002` (p. ej. `4242 4242 4242 0002`), que devuelven `402 PAYMENT_DECLINED`
y dejan la orden en `PENDING`.

## Documentación

| Documento | Contenido |
|-----------|-----------|
| [docs/configuracion.md](docs/configuracion.md) | Variables de entorno, perfiles y parámetros de negocio |
| [docs/arquitectura.md](docs/arquitectura.md) | Visión de conjunto, capas, modelo de datos, seguridad y E2E |
| [docs/api.md](docs/api.md) | Referencia de los 23 endpoints, contrato de errores y ejemplos `curl` |
| [docs/seguridad.md](docs/seguridad.md) | Autenticación JWT, autorización, CORS y política de secretos |
| [docs/operaciones.md](docs/operaciones.md) | Despliegue, Docker Compose, CI y operación |
| [docs/screenshots/](docs/screenshots/) | Capturas del flujo completo (13 imágenes) |

Documentación interactiva de la API (Swagger UI) al ejecutar el backend:
<http://localhost:8080/swagger-ui.html>

## Stack

| Componente | Tecnología |
|------------|------------|
| Backend | Java 17 · Spring Boot 3.5 · Spring Security (JWT HS256) · Spring Data JPA · Flyway |
| Frontend | React 18 · TypeScript 5.6 · Vite 5 · React Router 6 · Axios |
| Infra | PostgreSQL 15 (default) / H2 2.x (perfil `h2`) · Docker Compose · nginx · GitHub Actions (CI, CodeQL, E2E) |

## Estructura del repo

```text
Arquitectura_E-commerce_Ingesoft-II/
├── backend/            # API REST Spring Boot
├── frontend/           # SPA React + TypeScript
├── docs/               # Documentación
├── scripts/            # Verificación E2E y generador de capturas
├── .github/            # Workflows de CI, CodeQL y E2E
├── docker-compose.yml  # Postgres + backend + frontend
├── package.json        # Scripts del monorepo
├── CHANGELOG.md        # Historial de cambios
└── LICENSE             # AGPL-3.0
```

El árbol completo de `src/` está en [docs/arquitectura.md](docs/arquitectura.md).

## Verificación rápida

```bash
cd backend && mvnw.cmd test   # Windows · ./mvnw test en Linux/macOS
cd frontend && npm run test   # Vitest + React Testing Library
```

El linter **Checkstyle** corre en la fase `validate` de Maven: cualquier build
falla si el código viola [backend/checkstyle.xml](backend/checkstyle.xml).
La verificación end-to-end (puntos de control CP-1…CP-5 contra base de datos
limpia) está en [scripts/e2e-checkpoints.ps1](scripts/e2e-checkpoints.ps1).

## Estado y versiones

Módulos completos, verificación E2E en verde, v1.1.0. Historial en
[CHANGELOG.md](CHANGELOG.md).

## CI/CD de imágenes Docker (GHCR)

Pipeline reproducible de construcción, etiquetado y publicación de imágenes
en **GitHub Container Registry** (GHCR), gobernado por **tags semánticos** y
el **CHANGELOG**. Detalles completos en [docs/operaciones.md](docs/operaciones.md).

| Workflow | Disparador | Qué hace |
|----------|------------|----------|
| [`release.yml`](.github/workflows/release.yml) | push de tag `vX.Y.Z` | Valida formato semántico + presencia en CHANGELOG + orden de versiones; construye multiarquitectura; publica en GHCR con etiquetas deterministas; attestation + SBOM; escaneo Trivy (umbral CRITICAL/HIGH = 0); verificación de secretos; crea el release de GitHub con las notas del CHANGELOG |
| [`ci-build.yml`](.github/workflows/ci-build.yml) | push a ramas y PRs | Push: construye **sin publicar**. PR: publica con etiqueta **efímera** `pr-<n>-sha-<corto>` y la limpia al cerrar |

### Estrategia de etiquetas (release)

| Etiqueta | Cuándo | Propósito |
|----------|--------|-----------|
| `<versión>` (ej. `1.2.0`) | siempre | versión limpia del tag, sin prefijo `v` |
| `<major>` (ej. `1`) | siempre | major flotante, se actualiza automáticamente |
| `<major>.<minor>` (ej. `1.2`) | siempre | major.minor flotante |
| `latest` | solo releases estables | nunca en prereleases (`-rc`, `-beta`, …) |
| `sha-<corto>` | siempre | inmutable, derivada del SHA del commit → auditoría y rollback |

### Secretos: política

- **Build:** ningún secreto entra por `COPY` ni `ARG`. Los secretos de
  compilación (p. ej. credenciales de un registro externo) usan monturas de
  **BuildKit** (`--secret id=...,src=...`): se montan en `/run/secrets` solo
  durante el `RUN` que los declara y nunca persisten en capas ni en logs.
- **Runtime:** `JWT_SECRET`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` y
  `CORS_ALLOWED_ORIGINS` se inyectan **siempre por variables de entorno** de
  la plataforma de destino (Kubernetes Secret → env, compose, ECS). El
  backend falla al arrancar (fail-fast) si falta `JWT_SECRET` ≥ 32 bytes.
- **GHCR:** autenticación con el token del runner (`GITHUB_TOKEN`), sin
  tokens persistidos en disco ni en el entorno del job.

## Licencia

AGPL-3.0. Véase [LICENSE](LICENSE).
