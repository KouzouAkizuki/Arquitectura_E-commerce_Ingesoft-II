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

## Licencia

AGPL-3.0. Véase [LICENSE](LICENSE).
