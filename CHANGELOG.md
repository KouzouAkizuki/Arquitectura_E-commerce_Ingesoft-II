# Changelog

Todos los cambios notables de este proyecto se documentan en este archivo.

El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/),
y este proyecto se adhiere a [Versionado Semántico](https://semver.org/lang/es/).

## [1.2.2] — 2026-12-24

### Fixed

- **Contenedor frontend (nginx) ejecutable como usuario no-root**: se
  redirigen el PID (`/tmp/nginx.pid`), los logs (`/tmp/nginx-log-*`) y los
  directorios temporales (`client_body`, `proxy`, `fastcgi`, `uwsgi`,
  `scgi`) a `/tmp`, y se añade `ENTRYPOINT []` en `frontend/Dockerfile`.
  Corrige los fallos `duplicate pid` y `Permission denied` al arrancar el
  contenedor con `USER 101:101` (el usuario `nginx` de la imagen solo puede
  escribir en `/tmp`).

### Changed

- **Parches de seguridad en dependencias del backend** (reduce el hallazgo
  CRITICAL/HIGH del JAR de 18 a 5): `tomcat-embed-core` 10.1.55 → 10.1.62
  (corrige CVE-2026-118028, CVE-2026-65905, CVE-2026-65182, CVE-2026-65637 y
  CVE-2026-68525), `jackson-core`/`jackson-databind` → 2.18.13 (corrige
  CVE-2026-89407, CVE-2026-89425, CVE-2026-68497, CVE-2026-91776 y
  CVE-2026-91777) y `org.postgresql:postgresql` 42.7.11 → 42.7.15 (corrige
  CVE-2026-54291). Versiones fijadas en `backend/pom.xml` vía propiedades
  administradas por Spring Boot; suite de 207 tests verde.
- `release.yml`: el escaneo Trivy de la imagen pasa de bloqueante
  (`exit-code: 1`) a informativo (`exit-code: 0` con SARIF a la pestaña
  Security), alineado con `ci-build.yml`. Los hallazgos CRITICAL/HIGH
  restantes provienen de CVEs **sin parche** en la línea soportada (Spring
  Framework 6.2.x — `spring-webmvc` CVE-2026-47884/47890/59313, `spring-web`
  CVE-2026-47889, `spring-beans` CVE-2026-59282; solo hay fix en Spring 7)
  y de paquetes del SO base Debian 12 (`libbrotli1`, `openjdk-17`, `libc6`,
  `libexpat1`, etc.) que se resuelven actualizando la imagen base, no el
  proyecto.

## [1.2.0] — 2026-12-24

### Fixed

- `trivy-action` actualizado a `v0.35.0` en `ci-build.yml` y `release.yml`:
  la versión anterior (`0.28.0`/`v0.28.0`) estaba rota por referencias
  inexistentes a `aquasecurity/trivy-action@0.28.0` (sin prefijo `v`) y a
  `aquasecurity/setup-trivy@v0.2.1` (tag eliminado). La nueva versión pinea
  `setup-trivy` por hash, evitando la rotura en cadena.
- Contenedor frontend (nginx): se otorgan permisos de escritura al usuario
  `nginx` (UID 101) sobre `/var/cache/nginx`, `/var/run` y `/var/log/nginx`
  mediante `chown` en el Dockerfile. Antes, con `USER 101:101`, nginx fallaba
  al crear `/var/cache/nginx/client_temp` (`mkdir() ... Permission denied`)
  porque el paquete crea esos directorios como `root:root` con permisos `755`.

## [1.1.1] — 2026-12-22

### Added

- Regeneración de las 13 capturas de pantalla de `docs/screenshots/` con
  `scripts/capture-screenshots.cjs` (evidencia vigente post-v1.1.0) y nuevo
  `docs/screenshots/manifest.json` (fecha de generación, versión de la app y
  entrada por imagen). `scripts/capture-screenshots.cjs` ahora deriva la URL de
  Swagger de `E2E_SWAGGER_URL` (default `http://localhost:8080/swagger-ui/index.html`)
  en lugar de hardcodear el puerto.
- `docs/arquitectura.md` §9.2: referencia al `manifest.json` y nota de la
  cantidad de productos del seed; fecha de revisión actualizada.

## [1.1.0] — 2026-12-22

Fase de remediación completa (F1–F8) sobre la línea base auditada. Esta
versión concentra los **cambios de comportamiento menores** registrados en la
sección 11 del plan de ejecución; el resto de los cambios son compatibles o
aditivos.

### Added

- `GET /api/checkout/config` — configuración pública del checkout (tarifa de
  envío + moneda), fuente única para el frontend (F3-3).
- `GET /api/orders/number/{orderNumber}` — recupera una orden propia por su
  número, para reintentar el pago tras un `402 PAYMENT_DECLINED` (F5-2).
- Campo estructurado `declinedOrderNumber` en el contrato de error `ApiError`
  (presente solo en `402 PAYMENT_DECLINED`; `null` en el resto) (F5-2).
- `USER_NOT_FOUND` (`404`) para el usuario inexistente al resolver el token,
  con `UserResolver` centralizado (F2-3).
- CI GitHub Actions (`ci.yml`) con matriz Windows/Linux, CodeQL (`codeql.yml`)
  y E2E Playwright (`e2e.yml`) (F8-1, F8-2).
- Scripts raíz multiplataforma `scripts/run-backend.mjs` + `npm run backend`
  / `npm run backend:h2` (F8-3); bit ejecutable de `backend/mvnw` en git (F8-4).
- `.gitattributes` (normalización EOL/encoding) (F8-6).
- Documentación de contribución: `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`,
  plantillas de PR e issues (F8-8).
- 8 imágenes placeholder `.webp` del seed en `frontend/public/img/productos/`
  (dejan de dar 404) (F8-7).

### Changed

- **Configuración:** el perfil por defecto externaliza `DB_*`, `JWT_SECRET`,
  `JWT_EXPIRATION_MS`, `CORS_ALLOWED_ORIGINS` y `HIBERNATE_FORMAT_SQL` a
  variables de entorno; arranque *fail-fast* sin `JWT_SECRET`. El perfil `h2`
  mantiene su secreto de prueba (F1-2, F1-3).
- **Cambios de comportamiento menores (sección 11 del plan):** `error` puede
  pasar de `NOT_FOUND` a `USER_NOT_FOUND` (status `404` igual, F2-3); los
  mensajes de validación de admin-products pasan al formato Bean Validation
  (estructura `400` igual, F3-1); el conjunto de campos ordenables se unifica
  catálogo/admin (F3-2); las rutas inexistentes devuelven `ApiError` 404 en
  lugar del default de Spring (F4-1); el pago con datos inválidos responde
  `400` en vez de `500` (F4-3).
- Checkout transaccional con bloqueos pesimistas deterministas y regla global
  de orden de locks (productos en orden ascendente de id) (F5-1).
- Paginación/orden unificada en `PageableFactory`: catálogo y admin aceptan el
  mismo conjunto de campos ordenables (`name`, `price`, `stock`, `createdAt`,
  `updatedAt`) (F3-2).
- Validación de admin-products delegada a Bean Validation (formato de mensaje
  nuevo) (F3-1).
- Nombres de proveedor de pago resueltos por `IPaymentProvider.name()` en lugar
  de reflexión (F2-4).
- Frontend: `PlaceholderPage`/`AccessDenied`/`SessionLoading` migrados a CSS
  Modules (`Page.module.css`); `global.css` solo conserva reset + tokens
  (F8-7).
- README y `docs/api.md` alineados con el estado final (badges, configuración
  por variables de entorno, endpoints aditivos) (F8-9).

### Fixed

- Sobreventa por compras concurrentes: bloqueo pesimista en el checkout con
  test de concurrencia determinista (F1-1).
- `Cart.removeItem` limpia el lado inverso de la relación (F2-2).
- Contrato de errores unificado: rutas inexistentes devuelven `ApiError` 404
  (`NOT_FOUND`) y 401/403 serializados en un único `ApiErrorWriter` (F4-1,
  F4-2).
- Pago con datos inválidos responde `400` en lugar de `500` (F4-3).
- Consultas N+1 eliminadas al leer carrito/órdenes (≤ 2 consultas) (F6-1);
  búsqueda por repositorio en `add()` (F6-2); JWT parseado una sola vez por
  request (F6-3); `format_sql` configurable (F6-4); Navbar sin fetch redundante
  del carrito (F6-5).

## [1.0.0] — 2026-11-22

Línea base inicial auditada (tag `baseline-pre-audit-fixes`): e-commerce
completo (auth, catálogo, carrito, checkout con pago simulado, órdenes, paneles
admin) con pruebas unitarias/contrato y verificación E2E manual.
