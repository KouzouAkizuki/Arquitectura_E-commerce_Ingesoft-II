# Seguridad

Este documento responde: **¿cómo funciona la autenticación y la autorización?, ¿dónde viven los secretos?, ¿qué revisa el análisis automático y cuáles son las limitaciones conocidas del MVP?**

---

## 1. Autenticación: JWT HS256

| Aspecto | Valor | Fuente |
|---------|-------|--------|
| Algoritmo | HMAC-SHA256 (HS256) | [`JwtTokenProvider.java`](../backend/src/main/java/com/ingesoft/shop/security/JwtTokenProvider.java:46) (`Keys.hmacShaKeyFor`) |
| Secreto | `JWT_SECRET`, **≥ 32 bytes**, fail-fast al arrancar si falta o es corto | [`JwtTokenProvider.init()`](../backend/src/main/java/com/ingesoft/shop/security/JwtTokenProvider.java:38) |
| Expiración | `JWT_EXPIRATION_MS` (default `7200000` ms = 2 h) | [`application.yml`](../backend/src/main/resources/application.yml:53) |
| Claims | `sub` = email del usuario; `role` = `USER` \| `ADMIN`; `iat`/`exp` | [`JwtTokenProvider.generateToken`](../backend/src/main/java/com/ingesoft/shop/security/JwtTokenProvider.java:49) |
| Transporte | Header `Authorization: Bearer <token>` en cada petición | [`JwtAuthFilter.resolveToken`](../backend/src/main/java/com/ingesoft/shop/security/JwtAuthFilter.java:55) |
| Validación | Firma + expiración; usuario inexistente o inactivo → la petición continúa **sin autenticar** (no revela si el email existe) | [`JwtAuthFilter.authenticateWithClaims`](../backend/src/main/java/com/ingesoft/shop/security/JwtAuthFilter.java:69) |
| Sesión | **Stateless**: `SessionCreationPolicy.STATELESS`, sin cookies de sesión; el token viaja en el header | [`SecurityConfig.configureStatelessSessions`](../backend/src/main/java/com/ingesoft/shop/config/SecurityConfig.java:101) |
| Parseo | El token se parsea **una sola vez** por request (test dedicado) | [`JwtAuthFilterParseoUnicoTest`](../backend/src/test/java/com/ingesoft/shop/security/JwtAuthFilterParseoUnicoTest.java) |

**Almacenamiento en el frontend:** el SPA persiste el token en `localStorage` con clave `shop_token` ([`client.ts`](../frontend/src/api/client.ts:6)) y lo inyecta en cada request con un interceptor de Axios.

---

## 2. Autorización por rol

**Roles:** `USER` y `ADMIN` ([`Role.java`](../backend/src/main/java/com/ingesoft/shop/enums/Role.java)), almacenados en la columna `role` de `users` con `CHECK` en el esquema.

**Política de rutas** ([`SecurityConfig.configureAccessByRole`](../backend/src/main/java/com/ingesoft/shop/config/SecurityConfig.java:105)):

| Patrón | Método | Acceso |
|--------|--------|--------|
| `/api/auth/**` | POST | Público (registro/login) |
| `/api/products/**` | GET | Público (catálogo y detalle) |
| `/api/checkout/config` | GET | Público (tarifa de envío + moneda) |
| Rutas SpringDoc (`/swagger-ui/**`, `/v3/api-docs/**`, …) | — | Público |
| `/api/users/**`, `/api/cart/**`, `/api/checkout`, `/api/orders/**` | — | Autenticado (cualquier rol) |
| `/api/admin/**` | — | `hasRole("ADMIN")` |
| Resto | — | `anyRequest().permitAll()` |

**Defensa en profundidad:** además de la política por URL, los controllers admin usan `@PreAuthorize("hasRole('ADMIN')")` a nivel de método ([`AdminProductController.java`](../backend/src/main/java/com/ingesoft/shop/controller/AdminProductController.java:30), [`AdminOrderController.java`](../backend/src/main/java/com/ingesoft/shop/controller/AdminOrderController.java:28)); hay test de acceso que verifica `403` para USER en `/api/admin/**` ([`AdminAccessTest`](../backend/src/test/java/com/ingesoft/shop/service/AdminAccessTest.java)).

---

## 3. Contraseñas: BCrypt

- **Encoder único:** `BCryptPasswordEncoder` (fuerza 10 por defecto) como bean en [`SecurityConfig.passwordEncoder`](../backend/src/main/java/com/ingesoft/shop/config/SecurityConfig.java:129); nunca se almacena ni compara contraseña en texto plano.
- **Seed determinista:** [`V2__seed.sql`](../backend/src/main/resources/db/migration/V2__seed.sql:9) inserta hashes **precomputados** (generados una vez con el mismo encoder y verificados con `matches()`):
  - `admin@demo.com` → hash `$2a$10$…`
  - `user@demo.com` → hash `$2a$10$…`
- Las credenciales demo (`Admin123!` / `User123!`) son **datos públicos de prueba** del seed, no secretos; no deben usarse en ningún entorno real.

---

## 4. CORS restringido

[`CorsConfig`](../backend/src/main/java/com/ingesoft/shop/config/CorsConfig.java:18) define una lista blanca de orígenes:

| Origen por defecto | Contexto |
|--------------------|----------|
| `http://localhost:5173`, `http://127.0.0.1:5173` | Dev server del frontend (puerto fijo por contrato del monorepo) |
| `http://localhost:4173`, `http://127.0.0.1:4173` | Preview/arnés E2E |

Configuración: métodos `GET/POST/PUT/PATCH/DELETE/OPTIONS`; headers permitidos `Authorization, Content-Type, Accept, Origin, X-Requested-With`; `allowCredentials: true`; `maxAge: 3600`. El origen por defecto es `http://localhost:5173` ([`application.yml`](../backend/src/main/resources/application.yml:58)); se amplía con `CORS_ALLOWED_ORIGINS` (ver [configuracion.md](configuracion.md)). En Docker Compose el compose exporta los orígenes `5174/5173/4173` ([docker-compose.yml](../docker-compose.yml:39)).

---

## 5. Política de secretos

| Regla | Evidencia |
|-------|-----------|
| `.env` **nunca** se versiona | [`.gitignore`](../.gitignore:4) (líneas 4-7: `.env`, `.env/*`, `.env.local`, `.env.*.local`); el comentario indica que `.env/` del enunciado es «no tocar» |
| `.env.example` es la plantilla | [`backend/.env.example`](../backend/.env.example:1) documenta todas las variables con placeholders |
| Secretos de prueba solo en perfil `h2` y compose | [`application.yml`](../backend/src/main/resources/application.yml:82) (secreto demo del perfil h2), [`docker-compose.yml`](../docker-compose.yml:38) (secreto demo del compose) — **ambos son públicos por diseño** y marcados como «solo pruebas» |
| Fail-fast en producción/dev | Sin `JWT_SECRET` ≥ 32 bytes el backend no arranca ([`JwtTokenProvider.init`](../backend/src/main/java/com/ingesoft/shop/security/JwtTokenProvider.java:38)); no hay fallback silencioso |
| Credenciales demo son públicas | Solo del seed (`admin@demo.com`, `user@demo.com`); prohibido usar datos reales o tokens completos en documentación/capturas |

**Qué hacer si un secreto se filtra:** rotarlo (generar uno nuevo ≥ 32 bytes), invalidar los tokens emitidos (la expiración máxima es 2 h) y revisar el historial de git (un secreto commiteado permanece en el histórico aunque se borre en un commit posterior).

---

## 6. Análisis automático

| Herramienta | Alcance | Cuándo corre |
|-------------|---------|--------------|
| **CodeQL** | Java (backend) + JavaScript/TypeScript (frontend), build-mode manual para Java | push a `main`/`refactor` y PR a `main` ([`codeql.yml`](../.github/workflows/codeql.yml:1)) |
| **Checkstyle** | Estilo y defectos probables en `src/main` (excluye tests) | Fase `validate` de todo build Maven ([`pom.xml`](../backend/pom.xml:169)) |
| **JaCoCo** | Cobertura de ramas ≥ 85 % en `service.impl` (la capa con lógica de negocio/seguridad) | Fase `verify` ([`pom.xml`](../backend/pom.xml:141)) |

CodeQL es el control de seguridad principal del repo: analiza inyecciones, patrones inseguros de criptografía y manejo de secretos en cada push. Los resultados se ven en la pestaña *Security* del repositorio.

---

## 7. Limitaciones conocidas del MVP (estado documentado, no es bug)

Estas limitaciones son **deliberadas** para el alcance de la prueba técnica y están anotadas en el roadmap:

| # | Limitación | Implicación | Mitigación futura (roadmap) |
|---|------------|-------------|------------------------------|
| 1 | **Sin rate limiting** en `/api/auth/**` | Un atacante puede hacer fuerza bruta de credenciales | Limitar intentos por IP/cuenta (ej. Bucket4j) |
| 2 | **Sin refresh token / revocación** | Un token robado es válido hasta su expiración (máx. 2 h) | Refresh tokens con revocación en servidor |
| 3 | **Sin HTTPS** en el stack local | El token viaja en claro en entornos de demo | Terminación TLS en el proxy inverso (nginx) en despliegues reales |
| 4 | **JWT en `localStorage`** | Robable vía XSS | Cookies httpOnly + CSP |
| 5 | **`anyRequest().permitAll()`** | Sin riesgo hoy (no hay rutas fuera de `/api/**`), pero es una puerta abierta si se añaden | Endurecer a `denyAll` y documentar la excepción |
| 6 | **Pagos simulados** | Ninguna integración real con pasarelas; el «dinero» es ficticio | Sustituir `IPaymentProvider` por un proveedor real manteniendo la interfaz |
