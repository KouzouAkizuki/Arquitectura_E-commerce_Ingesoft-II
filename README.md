# E-commerce simplificado con checkout

> **Arquitectura E-commerce Ingesoft II** — Prueba técnica FullStack, Ingeniería de Software II (Ingesoft).

[![CI](https://github.com/ShryhakAkizuki/Arquitectura_E-commerce_Ingesoft-II/actions/workflows/ci.yml/badge.svg)](https://github.com/ShryhakAkizuki/Arquitectura_E-commerce_Ingesoft-II/actions/workflows/ci.yml)
[![CodeQL](https://github.com/ShryhakAkizuki/Arquitectura_E-commerce_Ingesoft-II/actions/workflows/codeql.yml/badge.svg)](https://github.com/ShryhakAkizuki/Arquitectura_E-commerce_Ingesoft-II/actions/workflows/codeql.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](LICENSE)
![Java 17](https://img.shields.io/badge/Java-17-orange)
![Node 20](https://img.shields.io/badge/Node-20-green)

E-commerce de un solo dominio (productos de tecnología) con registro de usuario,
catálogo, carrito, checkout y pago **simulado**. El proyecto está **completo**:
todos los módulos del enunciado están implementados, con pruebas unitarias y de
contrato (backend) y de componentes (frontend), y verificados end-to-end
(puntos de control CP-1…CP-5 desde base de datos limpia).

**Última actualización de la documentación:** 2026-11-22.

---

## Estado del proyecto (por módulo)

| Módulo | Notas |
|--------|-------|
| **Infraestructura** (Spring Boot, Maven, Flyway, perfiles) | Perfil `postgres` (default) y `h2` (plan B sin PostgreSQL); esquema completo versionado |
| **Esquema de BD completo** (users, products, carts, cart_items, orders, order_items, payments) | [`V1__init.sql`](backend/src/main/resources/db/migration/V1__init.sql) + seed demo en [`V2__seed.sql`](backend/src/main/resources/db/migration/V2__seed.sql) |
| **Auth** (registro, login, JWT, perfil propio) | Endpoints `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/users/me`, `PUT /api/users/me` |
| **Catálogo** (listado público, detalle, CRUD + stock admin) | Endpoints `GET /api/products`, `GET /api/products/{id}`, `GET|POST|PUT|DELETE|PATCH /api/admin/products/**` |
| **Carrito** (ver, agregar, cambiar cantidad, eliminar ítem) | Endpoints `GET /api/cart`, `POST /api/cart/items`, `PATCH|DELETE /api/cart/items/{itemId}`; validación de stock `INSUFFICIENT_STOCK` |
| **Checkout** (crear orden con pago simulado) | Endpoint `POST /api/checkout`; transaccional con bloqueos pesimistas (`SELECT ... FOR UPDATE`) contra sobreventa; pago simulado con tarjeta de rechazo configurable; la orden queda `PENDING` si el pago se rechaza |
| **Órdenes** (consultar las propias y gestión admin) | Endpoints `GET /api/orders/mine`, `GET /api/orders/mine/{id}` (usuario) y `GET /api/admin/orders`, `GET /api/admin/orders/{id}`, `PATCH /api/admin/orders/{id}/status` (admin); máquina de estados `PENDING → PAID → SHIPPED → DELIVERED` (+ `CANCELLED`); restitución de stock al cancelar una orden `PAID` |
| **Frontend** (React 18 + TypeScript + Vite, SPA) | Sesión global con JWT + perfil ([`AuthContext.tsx`](frontend/src/context/AuthContext.tsx)), estado global del carrito con el backend como fuente de verdad ([`CartContext.tsx`](frontend/src/context/CartContext.tsx), acceso vía [`useCart.ts`](frontend/src/hooks/useCart.ts)), capa de datos Axios espejo del contrato del backend ([`api/`](frontend/src/api)), rutas protegidas ([`ProtectedRoute.tsx`](frontend/src/components/ProtectedRoute.tsx), [`AdminRoute.tsx`](frontend/src/components/AdminRoute.tsx)) y navegación por sesión con insignia de carrito ([`Navbar.tsx`](frontend/src/components/Navbar.tsx)); páginas implementadas: [`LoginPage.tsx`](frontend/src/pages/LoginPage.tsx) (login con redirección por rol), [`RegisterPage.tsx`](frontend/src/pages/RegisterPage.tsx) (registro con confirmación de contraseña), [`ProfilePage.tsx`](frontend/src/pages/ProfilePage.tsx) (edición de perfil con reautenticación al cambiar el email), [`CatalogPage.tsx`](frontend/src/pages/CatalogPage.tsx) (catálogo público paginado con búsqueda), [`ProductDetailPage.tsx`](frontend/src/pages/ProductDetailPage.tsx) (detalle con cantidad limitada al stock y «Agregar al carrito»), [`CartPage.tsx`](frontend/src/pages/CartPage.tsx) (carrito: edición de cantidades con [`QuantitySelector.tsx`](frontend/src/components/QuantitySelector.tsx), eliminación de ítems y subtotal provisto por el backend; «Ir a checkout» lleva a `/checkout`), [`CheckoutPage.tsx`](frontend/src/pages/CheckoutPage.tsx) (checkout: dirección de envío, pago simulado, resumen del pedido con envío fijo, pantalla de éxito y pantalla de pago rechazado con reintento), [`MyOrdersPage.tsx`](frontend/src/pages/MyOrdersPage.tsx) (mis órdenes paginadas con insignia de estado, total y enlace al detalle), [`OrderDetailPage.tsx`](frontend/src/pages/OrderDetailPage.tsx) (detalle de orden: ítems con subtotales, totales, envío y pago), [`AdminProductsPage.tsx`](frontend/src/pages/admin/AdminProductsPage.tsx) (panel admin: CRUD de productos, ajuste de stock y desactivación), [`AdminOrdersPage.tsx`](frontend/src/pages/admin/AdminOrdersPage.tsx) (panel admin de órdenes: filtro por estado y transiciones de la máquina de estados) y [`StatusBadge.tsx`](frontend/src/components/StatusBadge.tsx) (insignia de estado reutilizable) |
| **Seguridad** (Spring Security, roles, filtros JWT, errores 401/403) | Política de rutas por rol en [`SecurityConfig.java`](backend/src/main/java/com/ingesoft/shop/config/SecurityConfig.java) |
| **Excepciones globales** (contrato de error `ApiError` + `ErrorCode`) | [`GlobalExceptionHandler.java`](backend/src/main/java/com/ingesoft/shop/exception/GlobalExceptionHandler.java) |
| **Documentación** (arquitectura, API) | Carpeta [`docs/`](docs) |

---

## Documentación

| Documento | Contenido |
|-----------|-----------|
| [docs/arquitectura.md](docs/arquitectura.md) | Visión de conjunto, capas, flujo de una petición, estado final por módulo, E2E y capturas |
| [docs/api.md](docs/api.md) | Endpoints implementados (Auth, Users, Products, Carrito, Checkout, Órdenes), contrato de errores, credenciales demo |
| [docs/screenshots/](docs/screenshots) | Capturas del flujo completo (catálogo, carrito, checkout éxito/rechazo, órdenes, paneles admin, Swagger) |

Documentación interactiva de la API (Swagger UI, disponible al ejecutar el backend):
<http://localhost:8080/swagger-ui.html>

---

## Stack tecnológico

### Backend

| Tecnología | Versión | Propósito |
|------------|---------|-----------|
| Java | 17 | Lenguaje del backend |
| Spring Boot | 3.5.x | Framework principal |
| Spring Security | 6.x (gestionado) | Autenticación JWT, roles, política de rutas |
| Spring Data JPA | 3.x (gestionado) | Persistencia (Hibernate) |
| Bean Validation | 3.x (gestionado) | Validación de entrada en DTOs (`@Valid`) |
| JJWT | 0.12.7 | Emisión y validación de tokens JWT (HS256) |
| Flyway | 10.x (gestionado) | Migraciones versionadas del esquema |
| PostgreSQL | 15+ | Base de datos local (perfil por defecto) |
| H2 | 2.x (runtime) | Base de datos embebida (perfil `h2`, plan B para máquinas sin PostgreSQL) |
| SpringDoc OpenAPI | 2.10.0 | Swagger UI / OpenAPI |
| Checkstyle | 10.26.1 | Linter, corrió en fase `validate` de Maven |
| JUnit 5 + Mockito | (test) | Pruebas unitarias |
| spring-security-test | (test) | Pruebas de contrato de API con MockMvc |

### Frontend

| Tecnología | Versión | Propósito |
|------------|---------|-----------|
| React | 18.3 | UI |
| TypeScript | 5.6 | Tipado estático del contrato del backend |
| Vite | 5.4 | Dev server (puerto `5173` fijo) y build |
| React Router | 6.28 | Ruteo de la SPA |
| Axios | 1.7 | Cliente HTTP con inyección de JWT |
| ESLint | 8.57 | Linter (`npm run lint` en `frontend/`) |
| Prettier | 3.4 | Formateador (`npm run format` en `frontend/`) |

### Raíz del monorepo

| Herramienta | Propósito |
|-------------|-----------|
| Node.js ≥ 18 + `concurrently` | Script `npm run dev` que levanta backend y frontend a la vez |

---

## Estructura del proyecto

```
Arquitectura_E-commerce_Ingesoft-II/
├── package.json                  # Scripts del monorepo (npm run dev)
├── LICENSE
├── README.md
├── CHANGELOG.md
├── CONTRIBUTING.md
├── CODE_OF_CONDUCT.md
├── docker-compose.yml            # Entorno reproducible (F8-11): Postgres + backend + frontend
├── .dockerignore
├── backend/Dockerfile            # Build multi-stage del backend (F8-11)
├── frontend/Dockerfile           # Build multi-stage del frontend + nginx (F8-11)
├── frontend/nginx.conf           # SPA + proxy /api → backend
├── docs/                         # Documentación del proyecto
│   ├── api.md
│   ├── arquitectura.md
│   └── screenshots/              # Capturas del flujo completo (13 PNG)
├── scripts/
│   ├── e2e-checkpoints.ps1       # Verificación E2E (57 aserciones)
│   ├── capture-screenshots.cjs   # Regenera las capturas (puppeteer-core + Edge)
│   └── package.json              # Dependencias del script de capturas
├── frontend/                     # Frontend (React 18 + TypeScript + Vite)
│   ├── index.html
│   ├── package.json
│   ├── vite.config.ts
│   ├── tsconfig.json
│   ├── tsconfig.node.json
│   ├── .eslintrc.cjs
│   ├── .prettierrc
│   └── src/
│       ├── main.tsx
│       ├── App.tsx
│       ├── api/
│       │   ├── client.ts
│       │   ├── admin.ts
│       │   ├── auth.ts
│       │   ├── cart.ts
│       │   ├── checkout.ts
│       │   ├── orders.ts
│       │   └── products.ts
│       ├── components/
│       │   ├── admin/
│       │   │   └── ProductForm.tsx
│       │   ├── AdminRoute.tsx
│       │   ├── EmptyState.tsx
│       │   ├── Layout.tsx
│       │   ├── Navbar.tsx
│       │   ├── Pagination.tsx
│       │   ├── ProductCard.tsx
│       │   ├── ProtectedRoute.tsx
│       │   ├── QuantitySelector.tsx
│       │   └── StatusBadge.tsx
│       ├── context/
│       │   ├── AuthContext.tsx
│       │   └── CartContext.tsx
│       ├── hooks/
│       │   ├── useAuth.ts
│       │   └── useCart.ts
│       ├── pages/
│       │   ├── admin/
│       │   │   ├── AdminOrdersPage.tsx
│       │   │   └── AdminProductsPage.tsx
│       │   ├── CartPage.tsx
│       │   ├── CatalogPage.tsx
│       │   ├── CheckoutPage.tsx
│       │   ├── LoginPage.tsx
│       │   ├── MyOrdersPage.tsx
│       │   ├── OrderDetailPage.tsx
│       │   ├── ProductDetailPage.tsx
│       │   ├── ProfilePage.tsx
│       │   └── RegisterPage.tsx
│       ├── styles/
│       │   ├── AdminOrdersPage.module.css
│       │   ├── AdminProductsPage.module.css
│       │   ├── CartPage.module.css
│       │   ├── CatalogPage.module.css
│       │   ├── CheckoutPage.module.css
│       │   ├── EmptyState.module.css
│       │   ├── global.css
│       │   ├── Layout.module.css
│       │   ├── LoginPage.module.css
│       │   ├── MyOrdersPage.module.css
│       │   ├── Navbar.module.css
│       │   ├── OrderDetailPage.module.css
│       │   ├── Pagination.module.css
│       │   ├── ProductCard.module.css
│       │   ├── ProductDetailPage.module.css
│       │   ├── ProductForm.module.css
│       │   ├── ProfilePage.module.css
│       │   ├── QuantitySelector.module.css
│       │   ├── RegisterPage.module.css
│       │   └── StatusBadge.module.css
│       └── types/
│           ├── api.ts
│           ├── auth.ts
│           ├── cart.ts
│           ├── order.ts
│           └── product.ts
└── backend/
    ├── mvnw / mvnw.cmd           # Maven Wrapper
    ├── pom.xml
    ├── checkstyle.xml            # Reglas del linter
    ├── .mvn/                     # Config del Maven Wrapper
    └── src/
        ├── main/
        │   ├── java/com/ingesoft/shop/
        │   │   ├── ShopApplication.java            # Punto de entrada Spring Boot
        │   │   ├── config/
        │   │   │   ├── CorsConfig.java             # CORS para el frontend (localhost:5173)
        │   │   │   └── SecurityConfig.java         # Política de rutas y roles, BCrypt, 401/403
        │   │   ├── controller/
        │   │   │   ├── AdminOrderController.java
        │   │   │   ├── AdminProductController.java
        │   │   │   ├── AuthController.java
        │   │   │   ├── CartController.java
        │   │   │   ├── CheckoutController.java
        │   │   │   ├── OrderController.java
        │   │   │   ├── ProductController.java
        │   │   │   └── UserController.java
        │   │   ├── dto/
        │   │   │   ├── request/
        │   │   │   │   ├── AddCartItemRequest.java
        │   │   │   │   ├── AdjustStockRequest.java
        │   │   │   │   ├── CheckoutRequest.java
        │   │   │   │   ├── LoginRequest.java
        │   │   │   │   ├── PaymentData.java
        │   │   │   │   ├── ProductRequest.java
        │   │   │   │   ├── RegisterRequest.java
        │   │   │   │   ├── UpdateCartItemRequest.java
        │   │   │   │   ├── UpdateOrderStatusRequest.java
        │   │   │   │   └── UpdateProfileRequest.java
        │   │   │   └── response/
        │   │   │       ├── CartItemResponse.java
        │   │   │       ├── CartResponse.java
        │   │   │       ├── LoginResponse.java
        │   │   │       ├── OrderDetailResponse.java
        │   │   │       ├── OrderResponse.java
        │   │   │       ├── ProductResponse.java
        │   │   │       └── UserResponse.java
        │   │   ├── entity/
        │   │   │   ├── Cart.java
        │   │   │   ├── CartItem.java
        │   │   │   ├── Order.java
        │   │   │   ├── OrderItem.java
        │   │   │   ├── Payment.java
        │   │   │   ├── Product.java
        │   │   │   └── User.java
        │   │   ├── enums/
        │   │   │   ├── OrderStatus.java
        │   │   │   ├── PaymentStatus.java
        │   │   │   └── Role.java
        │   │   ├── exception/
        │   │   │   ├── ApiError.java
        │   │   │   ├── BusinessException.java
        │   │   │   ├── ErrorCode.java
        │   │   │   └── GlobalExceptionHandler.java
        │   │   ├── repository/
        │   │   │   ├── CartItemRepository.java
        │   │   │   ├── CartRepository.java
        │   │   │   ├── OrderItemRepository.java
        │   │   │   ├── OrderRepository.java
        │   │   │   ├── PaymentRepository.java
        │   │   │   ├── ProductRepository.java
        │   │   │   └── UserRepository.java
        │   │   ├── security/
        │   │   │   ├── AppUserDetailsService.java
        │   │   │   ├── JwtAuthFilter.java
        │   │   │   └── JwtTokenProvider.java(HS256)
        │   │   └── service/
        │   │       ├── IAuthService.java
        │   │       ├── ICartService.java
        │   │       ├── ICheckoutService.java
        │   │       ├── IOrderAdminService.java
        │   │       ├── IOrderService.java
        │   │       ├── IPaymentService.java
        │   │       ├── IProductAdminService.java
        │   │       ├── IProductService.java
        │   │       ├── impl/
        │   │       │   ├── AuthServiceImpl.java
        │   │       │   ├── CartServiceImpl.java
        │   │       │   ├── CheckoutServiceImpl.java
        │   │       │   ├── OrderAdminServiceImpl.java
        │   │       │   ├── OrderServiceImpl.java
        │   │       │   ├── PaymentServiceImpl.java
        │   │       │   ├── ProductAdminServiceImpl.java
        │   │       │   └── ProductServiceImpl.java
        │   │       └── payment/
        │   │           ├── IPaymentProvider.java
        │   │           ├── PaymentResult.java
        │   │           └── SimulatedPaymentProvider.java
        │   └── resources/
        │       ├── application.yml
        │       └── db/migration/
        │           ├── V1__init.sql
        │           └── V2__seed.sql
        └── test/
```

---

## Requisitos previos

| Herramienta | Versión mínima | Notas |
|-------------|----------------|-------|
| JDK | 17 | Se recomienda 17 LTS o superior |
| Maven | 3.8+ | **No es necesario instalarlo**: el proyecto incluye `mvnw` / `mvnw.cmd` (Maven Wrapper) |
| Node.js | ≥ 18 | Script raíz `npm run dev` (concurrently) y frontend (Vite, ESLint, Prettier) |
| PostgreSQL | 15+ | **Requerida** para el perfil por defecto. Sin PostgreSQL use el perfil `h2` (plan B, ver [Ejecución](#ejecución)) |

### Base de datos (perfil por defecto: `postgres`)

Cree la base de datos local:

```sql
CREATE DATABASE shop;
```

Las credenciales de conexión se configuran por **variables de entorno** (ver
[Configuración](#configuración)); el perfil por defecto apunta a
`jdbc:postgresql://localhost:5432/shop` con usuario `postgres`.

El resto (tablas, índices, datos demo) lo crea **Flyway automáticamente** al
iniciar el backend: no hay scripts manuales que ejecutar.

> ¿Sin PostgreSQL? Use el perfil `h2` (base de datos embebida en memoria con
> `MODE=PostgreSQL` y las mismas migraciones):
> `npm run backend:h2` (o `mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=h2`).

### Configuración

La configuración del backend se externaliza a variables de entorno
(convención `${VAR:default}` en [`application.yml`](backend/src/main/resources/application.yml)).
Copia [`backend/.env.example`](backend/.env.example) como base y expórtalas en
tu shell (Maven **no** lee `.env` automáticamente).

| Variable | Default | Descripción |
|----------|---------|-------------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/shop` | URL JDBC del datasource (perfil por defecto) |
| `DB_USERNAME` | `postgres` | Usuario de la base de datos |
| `DB_PASSWORD` | (vacío) | Contraseña de la base de datos |
| `JWT_SECRET` | (vacío) | Clave HMAC-SHA256 (≥32 bytes) con que se firman los tokens JWT. **El perfil por defecto exige un valor propio (fail-fast); el perfil `h2` trae un secreto de prueba** |
| `JWT_EXPIRATION_MS` | `7200000` | Expiración del token en milisegundos (2 h) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Orígenes permitidos por CORS (separados por coma) |
| `HIBERNATE_FORMAT_SQL` | `false` | Formatea el SQL de Hibernate en el log (diagnóstico) |

El perfil `h2` **no requiere ninguna de estas variables**: usa su propia BD en
memoria y un secreto de prueba.

---

## Ejecución

### 1. Backend

```bash
cd backend
```

**Opción A — Perfil `postgres` (default, requiere PostgreSQL local):**

El perfil por defecto exige `JWT_SECRET` (≥32 bytes) en el entorno. Las
variables viven en `backend/.env` (no versionado); cópielas desde
[`.env.example`](backend/.env.example) y expórtelas antes de arrancar.

```bash
# Windows (cmd) — cargar .env y arrancar
for /f "tokens=1,* delims==" %A in ('findstr /v /b ^# .env') do set %A=%B
mvnw.cmd spring-boot:run

# Windows (PowerShell) — cargar .env y arrancar
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*([^#][^=]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
  }
}
.\mvnw.cmd spring-boot:run

# Linux / macOS — cargar .env y arrancar
set -a && . ./.env && set +a
./mvnw spring-boot:run
```

> Maven **no** lee `.env` automáticamente: las variables deben existir en el
> entorno del proceso (de ahí el `for /f` / `set -a`). Si el puerto 8080 está
> ocupado, añada `--server.port=8090` al comando de Maven.

**Opción B — Perfil `h2` (plan B, sin PostgreSQL):**

El perfil `h2` trae su propio secreto de prueba y BD en memoria: **no requiere
ninguna variable de entorno**.

```bash
# Windows (cmd)
mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=h2
# Linux / macOS
./mvnw spring-boot:run -Dspring-boot.run.profiles=h2
```

El backend queda disponible en <http://localhost:8080>
(o <http://localhost:8090> si usó `--server.port=8090`).
Swagger UI: <http://localhost:8080/swagger-ui.html>.

### 2. Frontend

```bash
cd frontend
npm install
npm run dev   # Vite → http://localhost:5173
```

Por defecto la API apunta a `http://localhost:8080/api`; para señalar otro
entorno, cree `frontend/.env.local` con
`VITE_API_URL=http://<host>:8080/api` ([`client.ts`](frontend/src/api/client.ts)).

### 3. Todo junto (script raíz)

```bash
npm install   # una sola vez
npm run dev   # levanta backend y frontend con concurrently
```

> El script raíz `backend` usa [`scripts/run-backend.mjs`](scripts/run-backend.mjs),
> un launcher Node que resuelve el wrapper correcto según la plataforma
> (`mvnw.cmd` en Windows, `./mvnw` en Linux/macOS), de modo que `npm run dev`
> funciona **sin dependencias de shell** en ambos sistemas operativos. Para
> arrancar solo el backend con base en memoria: `npm run backend:h2`.

### 4. Alternativa: Docker Compose (entorno reproducible, F8-11)

Si prefiere no instalar JDK/Node/PostgreSQL, el [`docker-compose.yml`](docker-compose.yml)
levanta el stack completo (Postgres 15 + backend + frontend servido por nginx,
que proxea `/api` al backend) con un solo comando:

```bash
docker compose up --build
```

| Servicio | URL en el host | Notas |
|----------|----------------|-------|
| Frontend | <http://localhost:5174> | nginx sirve la SPA y proxea `/api` → backend (misma red del compose) |
| Backend | <http://localhost:8081/api> | host `8081` → contenedor `8080` (evita choques con un stack local) |
| Postgres | `localhost:5432` | `shop` / `shop` / `shop`; datos en el volumen `db_data` |

Los puertos del host son `8081`/`5174` a propósito: en esta máquina existen
servicios previos en `8080`/`5173`; ajústelos en `docker-compose.yml` si su
entorno no los ocupa. El build del frontend fijó `VITE_API_URL=/api`, de modo
que la SPA llama al mismo origen y no depende de CORS ni de puertos del host.

Verificación rápida:

```bash
docker compose up --build -d
curl http://localhost:8081/api/products
```

Para apagar todo (conserva el volumen de datos): `docker compose down`.

### Pruebas

```bash
cd backend
mvnw.cmd test     # Windows
./mvnw test       # Linux/macOS
```

> El linter **Checkstyle** corre automáticamente en la fase `validate` de
> Maven (ver [backend/pom.xml](backend/pom.xml)): cualquier build o test falla
> si el código viola [checkstyle.xml](backend/checkstyle.xml).

Frontend (Vitest + React Testing Library), desde `frontend/`:

```bash
npm run test    # 13 tests: ProductCard, CartPage, CheckoutPage
```

### Verificación end-to-end (CP-1…CP-5)

[`scripts/e2e-checkpoints.ps1`](scripts/e2e-checkpoints.ps1) recorre el guion
completo de la sustentación contra una **base de datos limpia** (el backend
debe estar corriendo). Ejecuta 57 aserciones sobre la API real:

| Punto de control | Qué verifica |
|------------------|--------------|
| CP-1 | Registro (201/409), login, perfil propio, ruta admin denegada (403) |
| CP-2 | Catálogo público (8 productos, búsqueda, detalle) + CRUD admin (crear, actualizar, stock, soft delete → 404 en público) |
| CP-3 | Carrito: agregar, acumular, cambiar cantidad, subtotal, persistencia, `INSUFFICIENT_STOCK` (409) |
| CP-4 | Checkout exitoso (stock descontado, carrito vacío), rechazo `...0002` (402, orden `PENDING`, stock intacto) y reintento exitoso |
| CP-5 | Mis órdenes, admin `PAID → SHIPPED → DELIVERED`, transición inválida (409) y cancelación con restitución de stock |

```powershell
# Con el backend corriendo contra una BD limpia:
powershell -ExecutionPolicy Bypass -File scripts\e2e-checkpoints.ps1
```

Última ejecución (2026-11-22, BD recreada desde cero): **57/57 en verde**.

---

## Credenciales demo (seed)

El seed [`V2__seed.sql`](backend/src/main/resources/db/migration/V2__seed.sql)
inserta de forma determinista (hashes BCrypt precomputados):

| Rol | Email | Contraseña |
|-----|-------|-----------|
| Administrador | `admin@demo.com` | `Admin123!` |
| Usuario | `user@demo.com` | `User123!` |

También se insertan 8 productos demo (precios en COP; el de stock bajo,
`Cable USB-C 100W`, sirve para demostrar `409 INSUFFICIENT_STOCK` al agregarlo
al carrito o al hacer checkout).

Para el checkout simulado, cualquier tarjeta se acepta **salvo** las que tienen
sus dígitos terminados en `0002` (configurable vía `checkout.card-declined-suffix`):
sirven para demostrar `402 PAYMENT_DECLINED` (la orden queda `PENDING`).

---

## Endpoints implementados

| Método | Ruta | Autenticación | Descripción |
|--------|------|---------------|-------------|
| `POST` | `/api/auth/register` | No | Registrar usuario (siempre rol `USER`) |
| `POST` | `/api/auth/login` | No | Iniciar sesión → devuelve token JWT + datos del usuario |
| `GET` | `/api/users/me` | JWT | Datos del usuario autenticado |
| `PUT` | `/api/users/me` | JWT | Actualizar nombre, email y/o contraseña |
| `GET` | `/api/products` | No | Catálogo público paginado (búsqueda y orden) |
| `GET` | `/api/products/{id}` | No | Detalle de un producto disponible |
| `GET` | `/api/admin/products` | JWT + `ADMIN` | Listado completo (incluye desactivados) |
| `POST` | `/api/admin/products` | JWT + `ADMIN` | Crear producto |
| `PUT` | `/api/admin/products/{id}` | JWT + `ADMIN` | Actualizar producto |
| `DELETE` | `/api/admin/products/{id}` | JWT + `ADMIN` | Desactivar producto (soft delete) |
| `PATCH` | `/api/admin/products/{id}/stock` | JWT + `ADMIN` | Ajustar stock absoluto |
| `GET` | `/api/cart` | JWT | Carrito del usuario (se crea si no existe) |
| `POST` | `/api/cart/items` | JWT | Agregar producto (acumula la cantidad si ya está en el carrito) |
| `PATCH` | `/api/cart/items/{itemId}` | JWT | Cambiar la cantidad absoluta de un ítem |
| `DELETE` | `/api/cart/items/{itemId}` | JWT | Eliminar un ítem del carrito |
| `GET` | `/api/checkout/config` | No | Configuración pública del checkout (tarifa de envío + moneda); fuente única para el frontend |
| `POST` | `/api/checkout` | JWT | Crear orden con pago simulado; descuenta stock y vacía el carrito si el pago se confirma; ante rechazo devuelve `declinedOrderNumber` |
| `GET` | `/api/orders/mine` | JWT | Órdenes del usuario autenticado, paginadas (recientes primero) |
| `GET` | `/api/orders/mine/{id}` | JWT | Detalle de una orden propia (ítems + pago) |
| `GET` | `/api/orders/number/{orderNumber}` | JWT | Recupera una orden propia por su número (útil tras `402 PAYMENT_DECLINED` para reintentar el pago) |
| `GET` | `/api/admin/orders` | JWT + `ADMIN` | Listado de órdenes, paginado, con filtro opcional por `status` |
| `GET` | `/api/admin/orders/{id}` | JWT + `ADMIN` | Detalle de una orden (ítems + pago) |
| `PATCH` | `/api/admin/orders/{id}/status` | JWT + `ADMIN` | Avanzar el estado según la máquina de estados; reponer stock al cancelar desde `PAID` |

Detalle completo (bodies, códigos de error, ejemplos) en
[docs/api.md](docs/api.md).

---

## Rutas de la SPA (frontend)

| Ruta | Acceso | Página |
|------|--------|--------|
| `/` | Público | [`CatalogPage.tsx`](frontend/src/pages/CatalogPage.tsx): catálogo público paginado (10 por página) con búsqueda con debounce; estados de carga, error y vacío |
| `/product/:id` | Público | [`ProductDetailPage.tsx`](frontend/src/pages/ProductDetailPage.tsx): detalle con cantidad limitada al stock; «Agregar al carrito» con feedback de éxito y errores del backend textualmente para usuarios autenticados |
| `/cart` | JWT (tras [`ProtectedRoute.tsx`](frontend/src/components/ProtectedRoute.tsx)) | [`CartPage.tsx`](frontend/src/pages/CartPage.tsx): carrito con edición de cantidades (`QuantitySelector`), eliminación de ítems, subtotal provisto por el backend y CTA «Ir a checkout»; estados de carga, error con reintento y vacío |
| `/checkout` | JWT (tras [`ProtectedRoute.tsx`](frontend/src/components/ProtectedRoute.tsx)) | [`CheckoutPage.tsx`](frontend/src/pages/CheckoutPage.tsx): dirección de envío y pago simulado (Visa/Mastercard/PSE) con validación en cliente; resumen del pedido (ítems, subtotal del backend, envío fijo y total); pantalla de éxito con número de orden o, si la pasarela rechaza (tarjetas terminadas en `0002`), pantalla de pago rechazado con reintento; estados de carga, error con reintento y carrito vacío |
| `/login` | Público | [`LoginPage.tsx`](frontend/src/pages/LoginPage.tsx): validación en cliente, redirección por rol tras el login (`ADMIN` → `/admin/products`, `USER` → `/`) y cuentas demo del seed |
| `/register` | Público | [`RegisterPage.tsx`](frontend/src/pages/RegisterPage.tsx): registro con confirmación de contraseña; tras el `201` redirige a `/login` |
| `/profile` | JWT (tras [`ProtectedRoute.tsx`](frontend/src/components/ProtectedRoute.tsx)) | [`ProfilePage.tsx`](frontend/src/pages/ProfilePage.tsx): edición de nombre, email y contraseña; al cambiar el email se cierra la sesión para reautenticar |
| `/orders` | JWT (tras [`ProtectedRoute.tsx`](frontend/src/components/ProtectedRoute.tsx)) | [`MyOrdersPage.tsx`](frontend/src/pages/MyOrdersPage.tsx): mis órdenes paginadas (10 por página, recientes primero) con número de orden, fecha, ítems, insignia de estado, total y enlace al detalle; estados de carga, error con reintento y vacío |
| `/orders/:id` | JWT (tras [`ProtectedRoute.tsx`](frontend/src/components/ProtectedRoute.tsx)) | [`OrderDetailPage.tsx`](frontend/src/pages/OrderDetailPage.tsx): detalle de una orden propia — ítems con subtotales, totales (subtotal, envío, total), dirección de envío y pago (estado, método, transacción, motivo de rechazo); 404 → «Volver a mis órdenes», otros errores con reintento |
| `/admin/products` | JWT + `ADMIN` (tras [`AdminRoute.tsx`](frontend/src/components/AdminRoute.tsx)) | [`AdminProductsPage.tsx`](frontend/src/pages/admin/AdminProductsPage.tsx): CRUD de productos, ajuste de stock en línea y desactivación |
| `/admin/orders` | JWT + `ADMIN` (tras [`AdminRoute.tsx`](frontend/src/components/AdminRoute.tsx)) | [`AdminOrdersPage.tsx`](frontend/src/pages/admin/AdminOrdersPage.tsx): listado paginado con filtro por estado y acciones según la máquina de estados (enviar, entregar, cancelar con restitución de stock) |
| `*` | — | 404 — página no encontrada |

---

## Flujo completo paso a paso

Guion de la sustentación con las pantallas reales de la app.
Credenciales demo: `admin@demo.com` / `Admin123!` y `user@demo.com` / `User123!`.

### 1 · Catálogo público

Visite `http://localhost:5173` sin iniciar sesión: grid paginado con búsqueda
y detalle de producto.

| Catálogo | Detalle de producto |
|----------|---------------------|
| ![](docs/screenshots/01-catalogo.png) | ![](docs/screenshots/02-detalle-producto.png) |

### 2 · Registro y login

- Cree una cuenta en `/register` (o use las cuentas demo) e inicie sesión en `/login`.
- El admin llega a `/admin/products`; el usuario común a `/`. Un usuario común
  sobre una ruta admin recibe `403`.

| Login | Perfil |
|-------|--------|
| ![](docs/screenshots/03-login.png) | ![](docs/screenshots/10-perfil.png) |

### 3 · Carrito

Como usuario: agregue productos desde el catálogo o el detalle (el botón está
activo solo con sesión), cambie cantidades en `/cart` y persista el contenido
al recargar. Intentar exceder el stock (`Cable USB-C 100W`, disponible 2)
muestra `409 INSUFFICIENT_STOCK`.

![](docs/screenshots/04-carrito.png)

### 4 · Checkout: éxito, rechazo y reintento

En `/checkout`: dirección de envío, método y tarjeta.

- **Éxito** (cualquier tarjeta, p. ej. `4242 4242 4242 4242`): la orden queda
  `PAID`, el stock se descuenta y el carrito se vacía.
- **Rechazo** (tarjeta terminada en `0002`, p. ej. `4242 4242 4242 0002`):
  `402 PAYMENT_DECLINED`; la orden queda `PENDING`, el stock **no** se
  descuenta y la pantalla ofrece reintentar con otra tarjeta.

| Formulario | Éxito | Rechazado |
|-----------|-------|-----------|
| ![](docs/screenshots/05-checkout-form.png) | ![](docs/screenshots/06-checkout-exito.png) | ![](docs/screenshots/07-checkout-rechazado.png) |

### 5 · Órdenes

- `/orders`: historial propio con estado, totales y enlace al detalle.
- El admin en `/admin/orders` avanza el ciclo de vida: `PAID → SHIPPED →
  DELIVERED`; cancelar desde `PAID` **restituye el stock**. Transiciones
  inválidas responden `409 ORDER_STATUS_INVALID`.
- El admin en `/admin/products` gestiona el CRUD, el stock y la desactivación
  (soft delete: desaparece del catálogo público).

| Mis órdenes | Detalle de orden |
|-------------|------------------|
| ![](docs/screenshots/08-mis-ordenes.png) | ![](docs/screenshots/09-detalle-orden.png) |

| Panel admin: productos | Panel admin: órdenes |
|------------------------|----------------------|
| ![](docs/screenshots/11-admin-productos.png) | ![](docs/screenshots/12-admin-ordenes.png) |

### 6 · API documentada

Swagger UI con los endpoints de todos los módulos, lista en
<http://localhost:8080/swagger-ui.html> y guía narrativa en
[docs/api.md](docs/api.md).

![](docs/screenshots/13-swagger.png)

---

## Licencia

Este proyecto está licenciado bajo **GNU Affero General Public License v3.0**
(AGPL-3.0). Véase [LICENSE](LICENSE).

> **Decisión de licencia (F8-10):** se mantiene AGPL-3.0 de forma deliberada,
> coherente con la naturaleza de «software que se ejecuta a través de una red»
> del proyecto. Cambiarla (p. ej. a MIT) requeriría una decisión explícita del
> autor y no se hizo como parte de la remediación.
