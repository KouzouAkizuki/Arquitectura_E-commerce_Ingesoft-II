# Arquitectura — E-commerce simplificado con checkout

## 1. Resumen

Tienda online con autenticación por roles (usuario/administrador), gestión CRUD de productos y stock, carrito de compras persistente, checkout con pago simulado y trazabilidad de órdenes. La arquitectura prioriza **capas bien separadas**, **interfaces que desacoplan módulos** y **documentación como entregable**, para cumplir los criterios de evaluación.

### 1.1 Trazabilidad de requerimientos

| # | Requerimiento | Módulo responsable | Evidencia | Estado |
|---|---------------|--------------------|-----------|--------|
| 1 | Autenticación y gestión de usuarios segura | `backend: auth` (JWT + BCrypt); `frontend: pages` (login, registro y perfil) | Endpoints `/api/auth/*`, `/api/users/me`; páginas [`LoginPage.tsx`](../frontend/src/pages/LoginPage.tsx), [`RegisterPage.tsx`](../frontend/src/pages/RegisterPage.tsx), [`ProfilePage.tsx`](../frontend/src/pages/ProfilePage.tsx) | Implementado |
| 2 | CRUD productos, stock y órdenes para administradores | `backend: catalog` con `@PreAuthorize("hasRole('ADMIN')")`; `backend: orders` (gestión admin de órdenes con máquina de estados y restitución de stock); `frontend: pages/admin` (paneles de productos y de órdenes) | Endpoints `/api/admin/products/**` (CRUD + stock), `GET /api/admin/orders`, `GET /api/admin/orders/{id}`, `PATCH /api/admin/orders/{id}/status`; paneles [`AdminProductsPage.tsx`](../frontend/src/pages/admin/AdminProductsPage.tsx) (CRUD, stock y desactivación) y [`AdminOrdersPage.tsx`](../frontend/src/pages/admin/AdminOrdersPage.tsx) (gestión de estados) | Implementado |
| 3 | Carrito y checkout fluidos | `backend: cart` (carrito persistente con validación de stock) + `backend: checkout` (`POST /api/checkout` transaccional con pago simulado); `frontend: api` (capa de datos `api/cart.ts`, `api/checkout.ts` + sesión), estado global [`CartContext`](../frontend/src/context/CartContext.tsx)/[`useCart`](../frontend/src/hooks/useCart.ts) y páginas [`CartPage.tsx`](../frontend/src/pages/CartPage.tsx) (edición del carrito), [`CheckoutPage.tsx`](../frontend/src/pages/CheckoutPage.tsx) (finalizar compra con pago simulado) y acciones de agregar en [`ProductCard.tsx`](../frontend/src/components/ProductCard.tsx) y [`ProductDetailPage.tsx`](../frontend/src/pages/ProductDetailPage.tsx) | Endpoints `GET /api/cart`, `POST /api/cart/items`, `PATCH \| DELETE /api/cart/items/{itemId}`, `POST /api/checkout`; rutas `/` (tarjeta), `/product/:id` (detalle), `/cart` y `/checkout` (protegidas) | Implementado |
| 4 | Validaciones de stock y pagos | `CartServiceImpl` valida stock en agregar/actualizar; `CheckoutServiceImpl` re-valida stock bajo bloqueo pesimista (`INSUFFICIENT_STOCK`, `CART_EMPTY`) y procesa el pago simulado (`PAYMENT_DECLINED` → orden `PENDING`); el frontend muestra los rechazos de pago con una pantalla específica ([`CheckoutPage.tsx`](../frontend/src/pages/CheckoutPage.tsx)) | Endpoints de carrito y de checkout + códigos `INSUFFICIENT_STOCK`, `CART_EMPTY`, `PAYMENT_DECLINED` | Implementado |
| 5 | Interfaz clara de productos y detalles | `backend: catalog` (catálogo público); `frontend: pages` (catálogo y detalle) con componentes compartidos de la UI ([`CatalogPage.tsx`](../frontend/src/pages/CatalogPage.tsx), [`ProductDetailPage.tsx`](../frontend/src/pages/ProductDetailPage.tsx)) | Endpoints `GET /api/products`, `GET /api/products/{id}`; rutas `/` y `/product/:id` | Implementado |

### 1.2 Criterios de evaluación → estrategia

| Criterio | Cómo se cumple |
|----------|----------------|
| Buenas prácticas | Convenciones por capas, DTOs de entrada/salida, manejo global de errores, validación con Bean Validation, Checkstyle en el build |
| Pruebas unitarias | JUnit 5 + Mockito en backend, Vitest + RTL en frontend |

## 2. Visión general de la arquitectura

```mermaid
flowchart TB
    subgraph Cliente
        B[Navegador]
    end

    subgraph FrontendReactTS
        P["Paginas: Login, Registro, Perfil, Catálogo, Detalle, Carrito, Checkout, Órdenes, Paneles admin"]
        G["Guardas de ruta: ProtectedRoute, AdminRoute"]
        C["AuthContext: sesion global JWT + perfil"]
        K["CartContext: estado global del carrito (fuente: backend)"]
        A["Capa api Axios: cliente + modulos por dominio"]
        T["Tipos TS espejo del contrato"]
    end

    subgraph BackendSpringBoot
        CTRL[Controladores REST]
        SVC[Servicios: reglas de negocio]
        REPO[Repositorios Spring Data JPA]
        SEC[Seguridad JWT]
        PAY[Proveedor de pago simulado]
    end

    DB[(PostgreSQL local)]

    B --> P
    P --> G
    P --> C
    P --> K
    P --> A
    A -. tipos .-> T
    A -- HTTP JSON + JWT --> CTRL
    CTRL --> SVC
    SVC --> REPO
    SVC --> PAY
    SEC -. valida token .-> CTRL
    REPO --> DB
```

### 2.1 Capas backend y regla de dependencias

```text
Controller → Service (interface) → Repository → Database
      ↓              ↓
     DTO        Entity/DTO
```

- Los **controladores** solo traducen HTTP → DTO → servicio → HTTP. No contienen reglas de negocio.
- Los **servicios** se programan contra **interfaces** (`IProductService`, `ICartService`, `ICheckoutService`, `IOrderService`, `IOrderAdminService`, `IPaymentProvider`); la implementación se inyecta por el contenedor.
- Los **repositorios** son la única capa que conoce a las entidades JPA. Los servicios devuelven DTOs hacia afuera (la entidad no "fuga" fuera de la capa de datos).
- **Paginación y búsqueda** vía `Pageable` de Spring Data, no en el controlador.
- **Calidad de código:** Checkstyle corre en la fase `validate` del build (severidad `warning` ya rompe el build), configuración en [`checkstyle.xml`](../backend/checkstyle.xml).

### 2.2 Capas frontend y regla de dependencias

El frontend es una SPA (**React 18 + TypeScript + Vite**) en [`frontend/`](../frontend), con
**React Router** para el ruteo y **Axios** como único cliente HTTP:

```text
Página / Componente → api/* (funciones por dominio) → client.ts (Axios) → Backend
        ↓                    ↓
  context/hooks        types/* (espejo del contrato)
```

- **Capa de datos única** ([`api/`](../frontend/src/api)): un módulo por dominio de la API
  (`auth.ts`, `products.ts`, `cart.ts`, `checkout.ts`, `orders.ts`, `admin.ts`).
  Ningún componente usa Axios directamente: siempre consume `api/*`.
- **Tipos espejo del contrato** ([`types/`](../frontend/src/types)): cada interfaz declara el
  DTO de backend que refleja (p. ej. [`types/api.ts`](../frontend/src/types/api.ts) espeja
  `ApiError` y `Page<T>` de Spring Data). El contrato de errores del backend se vuelve un
  error tipado ([`ApiError`](../frontend/src/api/client.ts) en [`client.ts`](../frontend/src/api/client.ts))
  con `code` y `message` listos para mostrarse textualmente en la UI.
- **Sesión global** ([`AuthContext.tsx`](../frontend/src/context/AuthContext.tsx), acceso vía
  [`useAuth`](../frontend/src/hooks/useAuth.ts)): única fuente de verdad de la sesión.
  Persiste el JWT (clave `shop_token`) y un perfil cacheado (`shop_profile`) para pintar la
  UI sin esperar la red; al montar valida el token con `GET /users/me` y el backend
  siempre prevalece. El interceptor de [`client.ts`](../frontend/src/api/client.ts) inyecta el
  JWT en cada petición y, ante `401` (salvo en el propio login), limpia la sesión y
  redirige a `/login`.
- **Guardas de ruta:** [`ProtectedRoute`](../frontend/src/components/ProtectedRoute.tsx) exige
  sesión (redirige a `/login` guardando la ruta de origen);
  [`AdminRoute`](../frontend/src/components/AdminRoute.tsx) exige además rol `ADMIN` y muestra
  una pantalla 403 explícita. Mientras se valida el token persistido (`loading`), la
  navegación queda en estado de espera: evita el "destello" de enlaces o 403 equivocados.
- **Navegación por sesión** ([`Navbar.tsx`](../frontend/src/components/Navbar.tsx)): rama
  anónima (login/registro) vs. autenticada (carrito con insignia de cantidad, órdenes,
  perfil, panel admin solo si `role === 'ADMIN'`).
- **Contrato de red del monorepo:** el dev server de Vite corre en el puerto **5173 fijo**
  ([`vite.config.ts`](../frontend/vite.config.ts)) porque el CORS del backend apunta a
  `http://localhost:5173`; la URL base de la API se configura con `VITE_API_URL`
  (default `http://localhost:8080/api`).
- **Calidad de código:** ESLint + Prettier (`npm run lint` / `npm run format` en
  [`frontend/`](../frontend)).

### 2.3 Páginas de autenticación implementadas

Las primeras páginas de la UI (rutas `/login`, `/register` y `/profile` en
[`App.tsx`](../frontend/src/App.tsx)) siguen la misma regla de dependencias que
el resto de la SPA: consumen `api/*`, [`useAuth`](../frontend/src/hooks/useAuth.ts) y los
tipos espejo; ningún componente habla con Axios directamente.

| Página | Ruta | Comportamiento |
|--------|------|----------------|
| [`LoginPage`](../frontend/src/pages/LoginPage.tsx) | `/login` | Validación en cliente (email y contraseña obligatorios); si ya hay sesión, redirige por rol (`ADMIN` → `/admin/products`, `USER` → `/`); los errores del backend (p. ej. 401 `INVALID_CREDENTIALS`) se muestran textualmente; incluye las cuentas demo del seed |
| [`RegisterPage`](../frontend/src/pages/RegisterPage.tsx) | `/register` | Validación espejo de `RegisterRequest` (nombre ≤ 100, contraseña 8–72, confirmación); `POST /api/auth/register` → `201`; el 409 `EMAIL_ALREADY_REGISTERED` se muestra textualmente; al éxito redirige a `/login` pasando el email registrado en `state` |
| [`ProfilePage`](../frontend/src/pages/ProfilePage.tsx) | `/profile` (tras [`ProtectedRoute`](../frontend/src/components/ProtectedRoute.tsx)) | Muestra rol y fecha de alta; edición de nombre, email y contraseña vía `PUT /api/users/me` (contraseña vacía → `null`, no se modifica); si el email cambia, el JWT (subject = email anterior) deja de ser válido: se avisa al usuario y la sesión se cierra a los 2 s para volver a `/login` |

Convenciones comunes a las tres páginas:

- **Doble validación:** la validación en cliente duplica las reglas de Bean
  Validation del backend para reducir la latencia percibida; el backend sigue
  siendo la autoridad (códigos de negocio + re-validación).
- **Errores del backend tal cual:** `ApiError.message` se muestra en un
  `<p role="alert">`; solo los errores no tipados muestran un mensaje genérico.
- **Estados por botón:** `submitting` deshabilita el envío y cambia la etiqueta
  ("Iniciando sesión…", "Creando cuenta…", "Guardando…").
- **Estilos por módulo:** [`LoginPage.module.css`](../frontend/src/styles/LoginPage.module.css),
  [`RegisterPage.module.css`](../frontend/src/styles/RegisterPage.module.css) y
  [`ProfilePage.module.css`](../frontend/src/styles/ProfilePage.module.css)
  (CSS Modules, sin estilos globales por página).

### 2.4 Catálogo, detalle de producto y panel admin de productos

Las páginas nuevas (`/`, `/product/:id` y `/admin/products` en
[`App.tsx`](../frontend/src/App.tsx)) siguen la misma regla de dependencias que
el resto de la SPA: consumen `api/*`, [`useAuth`](../frontend/src/hooks/useAuth.ts)
y los tipos espejo; ningún componente habla con Axios directamente.

| Página | Ruta | Comportamiento |
|--------|------|----------------|
| [`CatalogPage`](../frontend/src/pages/CatalogPage.tsx) | `/` | Catálogo público paginado (`GET /api/products`, 10 por página) con búsqueda con debounce (400 ms); estados de carga, de error con botón «Reintentar» y vacío con «Limpiar búsqueda» cuando hay un filtro activo |
| [`ProductDetailPage`](../frontend/src/pages/ProductDetailPage.tsx) | `/product/:id` | Detalle del producto (`GET /api/products/{id}`): imagen con fallback, precio en COP y `updatedAt` en formato es-CO; la cantidad queda acotada al stock disponible; 404 → «Producto no encontrado»; «Agregar al carrito»: los usuarios autenticados agregan la cantidad seleccionada vía `useCart.add` con feedback de éxito y errores del backend textualmente; sin sesión, enlace a login |
| [`AdminProductsPage`](../frontend/src/pages/admin/AdminProductsPage.tsx) | `/admin/products` (tras [`AdminRoute`](../frontend/src/components/AdminRoute.tsx)) | Gestión de productos: tabla paginada que incluye desactivados, búsqueda, creación y edición vía [`ProductForm`](../frontend/src/components/admin/ProductForm.tsx), ajuste absoluto de stock en línea (entero ≥ 0, `PATCH .../stock`), desactivación con confirmación (soft delete) y mensaje de éxito que se oculta solo a los 4 s |

Componentes compartidos:

| Componente | Uso |
|------------|-----|
| [`ProductCard`](../frontend/src/components/ProductCard.tsx) | Tarjeta de la grilla del catálogo y del detalle: precio en COP con `Intl.NumberFormat` (es-CO), insignia de stock («Agotado», «Quedan N» cuando quedan ≤ 3, o «En stock»), imagen con `loading="lazy"` y fallback de error, y botón «Agregar al carrito» que suma 1 unidad vía `useCart.add` con feedback de éxito (2 s) y errores del backend textualmente |
| [`Pagination`](../frontend/src/components/Pagination.tsx) | Navegación de páginas con ventana con elipsis y `aria-current`; se oculta cuando el resultado ocupa una sola página |
| [`EmptyState`](../frontend/src/components/EmptyState.tsx) | Estado vacío/error genérico (`role="status"`) con ranura para acciones |

Convenciones comunes a las tres páginas:

- **Guarda de carreras:** `requestIdRef` descarta las respuestas que llegan
  desordenadas (p. ej. un cambio de búsqueda con una petición anterior aún
  en curso).
- **Debounce de búsqueda:** 400 ms entre la última tecla y la petición.
- **Validación en cliente espejo del backend:** [`ProductForm`](../frontend/src/components/admin/ProductForm.tsx)
  refleja `ProductRequest` (nombre ≤ 150, descripción ≤ 2000, URL de imagen
  ≤ 500) y el stock valida entero ≥ 0; el backend sigue siendo la autoridad.
- **Errores del backend tal cual:** `ApiError.message` se muestra en un
  `<p role="alert">`; solo los errores no tipados muestran un mensaje genérico.
- **Estilos por módulo:** 7 CSS Modules nuevos
  ([`CatalogPage.module.css`](../frontend/src/styles/CatalogPage.module.css),
  [`ProductDetailPage.module.css`](../frontend/src/styles/ProductDetailPage.module.css),
  [`AdminProductsPage.module.css`](../frontend/src/styles/AdminProductsPage.module.css),
  [`ProductCard.module.css`](../frontend/src/styles/ProductCard.module.css),
  [`Pagination.module.css`](../frontend/src/styles/Pagination.module.css),
  [`EmptyState.module.css`](../frontend/src/styles/EmptyState.module.css) y
  [`ProductForm.module.css`](../frontend/src/styles/ProductForm.module.css)).

### 2.5 Carrito: estado global, página y acciones de agregar

El módulo de carrito cierra el frontend del requerimiento 3. Sigue la misma
regla de dependencias que el resto de la SPA: las páginas y componentes
consumen la capa `api/*` y el contexto global; ningún componente habla con
Axios directamente.

**Estado global — [`CartContext`](../frontend/src/context/CartContext.tsx) (acceso vía [`useCart`](../frontend/src/hooks/useCart.ts)):**

- **El backend es la única fuente de verdad:** la persistencia vive en
  `/api/cart/**` (el carrito es por usuario y "persiste entre sesiones");
  el contexto solo refleja el último `CartResponse` (ítems, `subtotal`
  calculado en el servidor, `itemCount`). No se almacena en `localStorage`.
- **Carga al iniciar sesión:** cuando `user` pasa de `null` a un perfil,
  realiza `GET /api/cart`; al cerrar sesión limpia el estado local. Un
  contador monótono (`requestIdRef`) descarta respuestas desordenadas ante
  cambios de sesión o recargas.
- **Mutaciones contra la API:** `add` (POST `/cart/items`), `update`
  (PATCH `/cart/items/{itemId}`) y `remove` (DELETE `/cart/items/{itemId}`).
  El backend devuelve el `CartResponse` completo, que reemplaza el estado:
  precios capturados por el servidor, subtotal y validación de stock.
- **Propagación de errores:** los errores de mutación (p. ej. 409
  `INSUFFICIENT_STOCK`) se propagan al componente llamador como `ApiError`,
  cuyo mensaje se muestra textualmente.

El proveedor se monta en [`main.tsx`](../frontend/src/main.tsx) dentro de
`AuthProvider` (depende de la sesión vía `useAuth`), siguiendo el mismo
patrón que `AuthContext`/`useAuth`.

**Páginas y componentes:**

| Elemento | Ubicación | Comportamiento |
|----------|-----------|----------------|
| [`CartPage`](../frontend/src/pages/CartPage.tsx) | `/cart` (tras [`ProtectedRoute`](../frontend/src/components/ProtectedRoute.tsx)) | Listado de ítems: enlace al producto, precio unitario, total de la línea, [`QuantitySelector`](../frontend/src/components/QuantitySelector.tsx) y botón «Quitar»; cada cambio se persiste vía `useCart.update` / `useCart.remove` con estado pendiente por ítem (controles deshabilitados) y errores por ítem textualmente; si el backend rechaza (409 `INSUFFICIENT_STOCK`), la UI conserva la cantidad confirmada por el servidor. El resumen muestra el subtotal del backend y avisa de que el envío se aplica al finalizar la compra. Estados: carga (spinner), error de carga (con «Reintentar»), vacío (`EmptyState` con CTA al catálogo) y edición. «Ir a checkout» lleva a `/checkout` |
| [`QuantitySelector`](../frontend/src/components/QuantitySelector.tsx) | Reutilizable (usado en `CartPage`) | Componente puro de presentación: input controlado limitado a `[min, max]` en el cliente (ergonomía; la validación real de stock vive en el backend), botones `+`/`−` y estado `busy` que deshabilita el control mientras la petición se persiste |
| Agregar — [`ProductCard`](../frontend/src/components/ProductCard.tsx) | Catálogo (`/`) | «Agregar al carrito» suma 1 unidad vía `useCart.add` (la tarjeta no trae selector de cantidad); feedback de éxito de 2 s sobre el botón («Agregado ✓»); mensaje del backend textual ante rechazos; sin sesión, enlace a login. La guarda `productIdRef` descarta respuestas de adds obsoletas si la tarjeta se reutiliza para otro producto |
| Agregar — [`ProductDetailPage`](../frontend/src/pages/ProductDetailPage.tsx) | `/product/:id` | Selector de cantidad (acotado al stock) + «Agregar al carrito» que suma la cantidad elegida vía `useCart.add`; mismos feedback y manejo de errores que `ProductCard` |

Convenciones:

- **Sin validación de stock en cliente:** los controles de cantidad solo
  acotan por ergonomía; la autoridad es `CartServiceImpl`
  (409 `INSUFFICIENT_STOCK`).
- **Guardas de carrera:** `requestIdRef` (contexto) y `productIdRef`
  (tarjeta/detalle) descartan respuestas desordenadas ante cambios de sesión
  o de producto.
- **Estado pendiente por ítem:** mientras un ítem tiene una mutación en
  vuelo, sus controles quedan deshabilitados para evitar peticiones
  duplicadas.
- **Estilos por módulo:** 2 CSS Modules nuevos
  ([`CartPage.module.css`](../frontend/src/styles/CartPage.module.css) y
  [`QuantitySelector.module.css`](../frontend/src/styles/QuantitySelector.module.css)).

### 2.6 Checkout: finalizar compra con pago simulado

El flujo completo del backend, con los bloqueos pesimistas y la bifurcación de
pago, es el siguiente:

```mermaid
sequenceDiagram
    autonumber
    participant FE as CheckoutPage (SPA)
    participant C as CheckoutController
    participant S as CheckoutServiceImpl
    participant TT as TransactionTemplate
    participant CR as CartRepository
    participant PR as ProductRepository
    participant PS as PaymentServiceImpl
    participant PP as SimulatedPaymentProvider

    FE->>C: POST /api/checkout (shippingAddress + payment) [Bearer JWT]
    C->>S: checkout(email del token, request)
    S->>TT: execute(performCheckout)
    TT->>CR: findByUserIdForUpdate (lock pesimista)
    TT->>CR: findByCartIdForUpdate (ítems del carrito)
    alt carrito vacío
        TT-->>FE: 409 CART_EMPTY
    end
    loop cada ítem (productos en orden ascendente de id)
        TT->>PR: findByIdForUpdate (lock)
        PR-->>TT: ¿stock insuficiente?
        TT-->>FE: 409 INSUFFICIENT_STOCK (rollback, nada persiste)
    end
    TT->>PS: procesar pago (monto = subtotal + checkout.shipping-fee)
    PS->>PP: pay(amount, paymentData)
    alt tarjeta termina en checkout.card-declined-suffix ("0002")
        PP-->>PS: FAILED
        PS-->>FE: 402 PAYMENT_DECLINED (orden PENDING persistida, declinedOrderNumber)
    else tarjeta aceptada
        PP-->>PS: CONFIRMED (transactionId SIM-uuid)
        TT->>PR: descontar stock
        TT->>CR: vaciar carrito
        PS-->>FE: 201 OrderResponse (status PAID)
    end
```

*Fuentes:* [`CheckoutServiceImpl`](../backend/src/main/java/com/ingesoft/shop/service/impl/CheckoutServiceImpl.java),
[`SimulatedPaymentProvider`](../backend/src/main/java/com/ingesoft/shop/service/payment/SimulatedPaymentProvider.java),
[`application.yml`](../backend/src/main/resources/application.yml).

El módulo de checkout cierra el frontend del requerimiento 3 y consume el
endpoint `POST /api/checkout` ya documentado [`api.md`](api.md).
Sigue la misma regla de dependencias que el resto de la SPA: consume la capa
[`api/checkout.ts`](../frontend/src/api/checkout.ts) y
[`useCart`](../frontend/src/hooks/useCart.ts); ningún componente habla con
Axios directamente.

| Elemento | Ubicación | Comportamiento |
|----------|-----------|----------------|
| [`CheckoutPage`](../frontend/src/pages/CheckoutPage.tsx) | `/checkout` (tras [`ProtectedRoute`](../frontend/src/components/ProtectedRoute.tsx)) | Formulario en dos secciones — «1 · Dirección de envío» (textarea, ≤ 255) y «2 · Pago» (método `Visa`/`Mastercard`/`PSE`, número de tarjeta y titular) — con un resumen del pedido a la derecha (ítems con `lineTotal`, subtotal del backend, envío fijo y total). Estados: carga del carrito (spinner), error de carga (con «Reintentar»), carrito vacío ([`EmptyState`](../frontend/src/components/EmptyState.tsx) con CTA al catálogo), formulario, éxito y rechazo |
| Pantalla de éxito | Tras `201` | Muestra `orderNumber` y `total` pagado; llama a `useCart.refresh()` (el backend ya dejó el carrito vacío); CTAs «Ver mis órdenes» (`/orders`) y «Seguir comprando» (`/`) |
| Pantalla de pago rechazado | `402 PAYMENT_DECLINED` | Muestra el mensaje del backend tal cual y el `orderNumber` extraído del mensaje (regex `ORD-…`); informa que la orden quedó `PENDING`, que el stock no se descontó y que puede reintentar con otra tarjeta; CTAs «Reintentar el pago» (vuelve al formulario) y «Volver al catálogo» |
| Otros errores | Cualquier otro `ApiError` | `ApiError.message` en un `<p role="alert">` bajo el formulario; solo los errores no tipados muestran un mensaje genérico |

Convenciones:

- **Envío fijo:** la página **no** hardcodea la tarifa: la obtiene del
  endpoint público `GET /api/checkout/config`
  ([`getCheckoutConfig`](../frontend/src/api/checkout.ts)) al montar y la
  guarda en estado (`shippingFee`). Si la llamada falla, el resumen muestra
  la tarifa como no disponible en lugar de inventar un valor. El total que
  confirma la compra es el de la respuesta `OrderResponse`, no el del
  resumen local.
- **Validación en cliente espejo del backend:** dirección obligatoria
  (≤ 255), método obligatorio (≤ 30), número de tarjeta de 13–19 dígitos
  (≤ 25 caracteres); el backend sigue siendo la autoridad.
- **Formateo de tarjeta:** el input de tarjeta acepta solo dígitos, se
  agrupa en bloques de 4 mientras se escribe (máx. 19) y usa
  `inputMode="numeric"` / `autoComplete="cc-number"`.
- **Ayuda de demo:** el hint del input de tarjeta indica que las tarjetas
  terminadas en `0002` son rechazadas por la pasarela simulada (para
  demostrar el flujo de rechazo de [`api.md`](api.md)).
- **Fuente de verdad del resumen:** los ítems, el subtotal y el total se
  derivan de `useCart`; la página no recalcula precios.
- **Estados por botón:** `submitting` deshabilita el envío y cambia la
  etiqueta ("Procesando pago…").
- **Ruta protegida:** `/checkout` pasó de pública (placeholder) a protegida
  con [`ProtectedRoute`](../frontend/src/components/ProtectedRoute.tsx) en
  [`App.tsx`](../frontend/src/App.tsx); el botón «Ir a checkout» de
  [`CartPage`](../frontend/src/pages/CartPage.tsx) ya no apunta a un
  placeholder.
- **Estilos por módulo:** 1 CSS Module nuevo
  ([`CheckoutPage.module.css`](../frontend/src/styles/CheckoutPage.module.css)).

### 2.7 Órdenes: mis órdenes, detalle de orden y panel admin

El módulo de órdenes cierra el frontend de la trazabilidad de compras (lado usuario,
3) y de la gestión admin de órdenes (2), y consume los endpoints ya documentados
en [`api.md`](api.md). Sigue la misma regla de dependencias que el
resto de la SPA: las páginas consumen la capa
[`api/orders.ts`](../frontend/src/api/orders.ts) (consultas del usuario) y
[`api/admin.ts`](../frontend/src/api/admin.ts) (gestión) con los tipos espejo de
[`types/order.ts`](../frontend/src/types/order.ts); ningún componente habla con
Axios directamente.

| Elemento | Ubicación | Comportamiento |
|----------|-----------|----------------|
| [`MyOrdersPage`](../frontend/src/pages/MyOrdersPage.tsx) | `/orders` (tras [`ProtectedRoute`](../frontend/src/components/ProtectedRoute.tsx)) | Listado paginado de las órdenes propias (`GET /api/orders/mine`, 10 por página, recientes primero): número de orden y fecha en formato es-CO, resumen de ítems («N × producto»), [`StatusBadge`](../frontend/src/components/StatusBadge.tsx) con el estado, total en COP y enlace «Ver detalle →» a `/orders/{id}`. Estados: carga (spinner), error con botón «Reintentar» (muestra `ApiError.message`), vacío (`EmptyState` con CTA al catálogo) y paginación con [`Pagination`](../frontend/src/components/Pagination.tsx) |
| [`OrderDetailPage`](../frontend/src/pages/OrderDetailPage.tsx) | `/orders/:id` (tras [`ProtectedRoute`](../frontend/src/components/ProtectedRoute.tsx)) | Detalle de una orden propia (`GET /api/orders/mine/{id}`): encabezado con `orderNumber`, fecha de realización y [`StatusBadge`](../frontend/src/components/StatusBadge.tsx); tres tarjetas — **Ítems** (tabla con precio unitario, cantidad y subtotal por línea, más totales: subtotal, envío y total), **Dirección de envío** y **Pago** (estado con color —Pendiente/Confirmado/Fallido—, método, `transactionId` y fecha de procesamiento; «Motivo de rechazo» cuando el pago falló, y «Sin registro de pago todavía.» si aún no hay `Payment`). 404 `ORDER_NOT_FOUND` → CTA «Volver a mis órdenes»; otros errores → «Reintentar» |
| [`AdminOrdersPage`](../frontend/src/pages/admin/AdminOrdersPage.tsx) | `/admin/orders` (tras [`AdminRoute`](../frontend/src/components/AdminRoute.tsx)) | Gestión de órdenes (`GET /api/admin/orders`, 10 por página, con filtro por estado —todos, `PENDING`, `PAID`, `SHIPPED`, `DELIVERED`, `CANCELLED`—): tabla con número de orden + fecha, resumen de ítems, total, [`StatusBadge`](../frontend/src/components/StatusBadge.tsx) y acciones según la máquina de estados ([`api.md`](api.md)): `PENDING` → «Cancelar»; `PAID` → «Enviar» o «Cancelar» (avisa que se restituye el stock); `SHIPPED` → «Entregar»; `DELIVERED`/`CANCELLED` → sin acciones. Cada transición pide confirmación, deshabilita las acciones de todas las filas mientras hay una petición en vuelo y actualiza la fila con la respuesta del backend; el mensaje de éxito se oculta solo a los 4 s. Estados: carga, error con «Reintentar», vacío (con mensaje distinto si el filtro no es «Todos») y paginación |
| [`StatusBadge`](../frontend/src/components/StatusBadge.tsx) | Reutilizable (las 3 páginas anteriores) | Componente puro de presentación: etiqueta del estado de la orden en español («Pendiente de pago», «Pagada», «Enviada», «Entregada», «Cancelada») con clase de color por estado y `title` con la etiqueta completa |

Convenciones:

- **La máquina de estados vive en el backend:** las acciones del panel admin solo
  reflejan las transiciones válidas documentadas en [`api.md`](api.md)
  (`PENDING → CANCELLED`, `PAID → SHIPPED | CANCELLED`, `SHIPPED → DELIVERED`); la
  transición final la autoriza el servicio (409 `ORDER_STATUS_INVALID` si el estado
  cambió entre la carga y el clic, y el error se muestra textualmente).
- **Formateo es-CO:** precios con `Intl.NumberFormat('es-CO', { currency: 'COP' })`
  y fechas con `Intl.DateTimeFormat('es-CO')`.
- **Guardas de carrera:** `requestIdRef` descarta respuestas desordenadas ante
  cambios de página o de filtro.
- **Rutas protegidas:** `/orders`, `/orders/:id` y `/admin/orders` pasaron de
  públicas (placeholders) a protegidas con [`ProtectedRoute`](../frontend/src/components/ProtectedRoute.tsx)
  / [`AdminRoute`](../frontend/src/components/AdminRoute.tsx) en [`App.tsx`](../frontend/src/App.tsx);
  el CTA «Ver mis órdenes» de [`CheckoutPage`](../frontend/src/pages/CheckoutPage.tsx)
  ya no apunta a un placeholder.
- **Estilos por módulo:** 4 CSS Modules nuevos
  ([`MyOrdersPage.module.css`](../frontend/src/styles/MyOrdersPage.module.css),
  [`OrderDetailPage.module.css`](../frontend/src/styles/OrderDetailPage.module.css),
  [`AdminOrdersPage.module.css`](../frontend/src/styles/AdminOrdersPage.module.css) y
  [`StatusBadge.module.css`](../frontend/src/styles/StatusBadge.module.css)).

## 3. Diseño de base de datos

```mermaid
erDiagram
    USERS ||--o{ CARTS : tiene
    USERS ||--o{ ORDERS : realiza
    CARTS ||--|{ CART_ITEMS : contiene
    PRODUCTS ||--o{ CART_ITEMS : "referencia en"
    ORDERS ||--|{ ORDER_ITEMS : contiene
    PRODUCTS ||--o{ ORDER_ITEMS : "referencia en"
    ORDERS ||--|| PAYMENTS : paga_con

    USERS {
        uuid id PK
        string name
        string email UK
        string password_hash
        string role
        boolean active
        timestamptz created_at
    }
    PRODUCTS {
        uuid id PK
        string name
        string description
        numeric price
        int stock
        string image_url
        boolean available
        timestamptz updated_at
    }
    CARTS {
        uuid id PK
        uuid user_id FK,UK
    }
    CART_ITEMS {
        uuid id PK
        uuid cart_id FK
        uuid product_id FK
        int quantity
        numeric unit_price
    }
    ORDERS {
        uuid id PK
        uuid user_id FK
        string order_number UK
        string status
        numeric subtotal
        numeric shipping
        numeric total
        string shipping_address
        timestamptz created_at
    }
    ORDER_ITEMS {
        uuid id PK
        uuid order_id FK
        uuid product_id FK
        string product_name
        numeric unit_price
        int quantity
    }
    PAYMENTS {
        uuid id PK
        uuid order_id FK
        string status
        string provider
        string method
        string transaction_id
        numeric amount
        string failure_reason
        timestamptz processed_at
    }
```

El esquema implementado en [`V1__init.sql`](../backend/src/main/resources/db/migration/V1__init.sql) coincide con este ER. **Decisiones clave**:

| Decisión | Justificación |
|----------|---------------|
| `ORDER_ITEMS` denormaliza `product_name` y `unit_price` | Una orden es un **histórico inmutable**: si el admin cambia el precio o el nombre después, la orden no se modifica |
| `CART_ITEMS.unit_price` se captura al momento de agregar | El carrito refleja el precio vigente cuando el usuario agregó el producto; se re-valida en checkout |
| `PAYMENTS` con `transaction_id` y `failure_reason` | Trazabilidad: se puede demostrar el flujo de pago rechazado con evidencia |
| Enums de dominio como `VARCHAR` + `CHECK` | Portabilidad PostgreSQL/H2 (H2 no soporta `CREATE TYPE ... AS ENUM`) |
| Índices en `orders.user_id`, `orders.status`, `products.available`, `cart_items.cart_id` | Consultas frecuentes (mis órdenes, listado admin, catálogo activo, carga de carrito) |
| `CART_ITEMS` con restricción única `cart_id + product_id` | Un producto aparece una sola vez por carrito: re-agregarlo **acumula** la cantidad en lugar de duplicar el ítem |

**Migraciones con Flyway** (`V1__init.sql`, `V2__seed.sql`): esquema versionado, reproducible y dueño único del esquema (`ddl-auto: validate`). Seed determinístico: 1 admin, 1 usuario y 8 productos (uno con stock bajo para demostrar `INSUFFICIENT_STOCK`).

## 4. Seguridad

- **JWT** HS256 con expiración de 2 h (configurable en `application.yml`). El token se emite en `/api/auth/login` y se envía en header `Authorization: Bearer <token>`.
- **BCrypt** para hashes de contraseña (nunca en texto plano; fuerza 10).
- **Roles:** `USER` y `ADMIN`. Rutas admin protegidas con `@PreAuthorize("hasRole('ADMIN')")` (habilitado con `@EnableMethodSecurity` en [`SecurityConfig.java`](../backend/src/main/java/com/ingesoft/shop/config/SecurityConfig.java)); `/api/users/me` solo con el propio JWT.
- **CORS** restringido al origen del frontend local (`http://localhost:5173`).
- **Validación de entrada** en registro/login (email válido, longitud de contraseña) con Bean Validation.

```mermaid
sequenceDiagram
    participant F as Frontend
    participant C as AuthController
    participant S as AuthService
    participant J as JwtTokenProvider

    F->>C: POST /api/auth/register
    C->>S: register(dto)
    S-->>F: 201 Created
    F->>C: POST /api/auth/login
    C->>S: login(email, password)
    S->>J: generateToken(user)
    J-->>S: jwt
    S-->>F: 200 + token + perfil
    Note over F: interceptor axios agrega el token a cada peticion
```

## 5. Contrato API

Base URL: `http://localhost:8080/api`. La referencia completa por endpoint con ejemplos `curl`, formato de error y códigos de negocio está en [`api.md`](api.md). Resumen:

| Dominio | Endpoints | Acceso |
|---------|-----------|--------|
| Auth | `POST /auth/register`, `POST /auth/login` | Público |
| Users | `GET /users/me`, `PUT /users/me` | Usuario |
| Products | `GET /products`, `GET /products/{id}` | Público |
| Products (admin) | `GET/POST /admin/products`, `PUT/DELETE /admin/products/{id}`, `PATCH /admin/products/{id}/stock` | Admin |
| Cart | `GET /cart`, `POST /cart/items`, `PATCH /cart/items/{itemId}`, `DELETE /cart/items/{itemId}` | Usuario |
| Checkout | `POST /checkout` | Usuario |
| Orders (usuario) | `GET /orders/mine`, `GET /orders/mine/{id}` | Usuario |
| Orders (admin) | `GET /admin/orders`, `GET /admin/orders/{id}`, `PATCH /admin/orders/{id}/status` | Admin |
| Docs | `/swagger-ui.html` | Público |

**Formato de error estándar** (todo el backend responde igual):

```json
{
  "status": 409,
  "code": "INSUFFICIENT_STOCK",
  "message": "El producto 'Cable USB-C' no tiene suficiente stock (disponible: 2, solicitado: 5)",
  "timestamp": "2026-11-09T23:00:00Z"
}
```

Códigos de negocio: `EMAIL_ALREADY_REGISTERED`, `INVALID_CREDENTIALS`, `PRODUCT_NOT_FOUND`, `INSUFFICIENT_STOCK`, `CART_EMPTY`, `PAYMENT_DECLINED`, `ORDER_NOT_FOUND`, `FORBIDDEN`, `ORDER_STATUS_INVALID`.

## 6. Manejo de errores y calidad

- **Backend:** `@ControllerAdvice` global → excepciones de negocio (`BusinessException` con código) mapeadas al formato; `400` para validación, `401/403` para seguridad, `404` para no encontrado, `409` para conflictos de stock/estado, `402` para pago rechazado.
- **Transaccionalidad:** `@Transactional` en operaciones que tocan stock+orden+pago (p. ej. `PaymentServiceImpl`); el checkout usa `TransactionTemplate` para delimitar el programa-todo-o-nada y lanzar el `402 PAYMENT_DECLINED` **fuera** de la transacción (la orden `PENDING` y el pago `FAILED` sí se persisten). Rollback automático ante cualquier excepción de negocio.
- **Frontend:** interceptores centralizados de Axios, estados de carga/error/vacío en cada página de listado, mensajes de error del backend mostrados textualmente.
- **Linters:** Checkstyle (backend, **ya activo** en la fase `validate` del build) + ESLint + Prettier.

## 7. Pruebas y calidad (estado final)

### 7.1 Pruebas implementadas

Inventario verificado sobre el árbol de `backend/src/test` y `frontend/src`:
**22 clases de test en backend** (`service/` y `security/`), **6 suites de
componentes en frontend** (`__tests__/`) y **5 specs E2E** (`frontend/e2e/`).

| Capa | Herramienta | Suites | Casos cubiertos |
|------|-------------|-------|-----------------|
| Servicios backend | JUnit 5 + Mockito | 20 clases en `service/`: `AuthServiceTest`, `ProductServiceTest`, `CartServiceTest`, `CheckoutServiceTest`, `PaymentServiceTest`, `ProductAdminServiceImplTest`, `OrderAdminServiceImplTest`, `AdminAccessTest`, `AdminProductValidationTest`, `ApiErrorContractTest`, `NotFoundErrorContractTest`, `UserNotFoundApiTest`, `SwaggerAvailabilityTest` | `AuthService`: email repetido, credenciales inválidas, login emite token; `ProductService`: validaciones de creación, listado solo `available`; `CheckoutService`: stock insuficiente (nada se persiste), pago rechazado (se conserva `PENDING`, stock intacto), éxito (stock descontado, carrito vacío); `PaymentService`: mapeo CONFIRMED/FAILED |
| Seguridad backend | JUnit 5 + Mockito | 2 clases en `security/`: `JwtTokenProviderTest`, `JwtAuthFilterParseoUnicoTest` | Emisión y validación del JWT (HS256) y parseo único del token por request |
| Concurrencia y consultas | JUnit 5 + Spring Boot Test | `StockConcurrencyIntegrationTest`, `OrderAdminServiceConcurrencyTest`, `CartQueryPerformanceIntegrationTest`, `OrderDetailQueryPerformanceIntegrationTest` | Checkouts concurrentes sin sobreventa, cancelación concurrente con restitución de stock y ausencia de consultas N+1 |
| Componentes frontend | Vitest + React Testing Library | 6 suites en `__tests__/`: `ProductCard`, `Navbar`, `CartPage`, `CheckoutPage`, `AuthContext`, `CartContext` | `ProductCard`: muestra datos y dispara «agregar al carrito»; ítem de carrito: cambiar cantidad dispara la acción; `CheckoutPage`: formulario inválido bloquea el envío y el resultado de error muestra motivo con reintento |
| E2E | Playwright (Chromium) | 5 specs en `frontend/e2e/`: `auth`, `catalog`, `cart`, `checkout`, `admin` | Ver §7.3 |

Cada test documenta **arrangement–action–assertion** y el requerimiento que cubre → evidencia directa para la sustentación. Ejecución: `mvnw.cmd test` (backend) y `npm run test` (frontend).

**Umbrales obligatorios en el build:** Checkstyle corre en la fase `validate` y
JaCoCo exige **≥ 85 % de cobertura de ramas** en `com.ingesoft.shop.service.impl`
en la fase `verify` (configuración en [`pom.xml`](../backend/pom.xml)).

### 7.2 Verificación end-to-end

El guion completo de los puntos de control se verifica de extremo a extremo con [`scripts/e2e-checkpoints.ps1`](../scripts/e2e-checkpoints.ps1): contra una **base de datos limpia** (Flyway re-migra V1+V2) y el backend corriendo, el script ejecuta 57 aserciones sobre la API real (registro → login → perfil → 403 admin; catálogo + CRUD admin; carrito con persistencia y `INSUFFICIENT_STOCK`; checkout exitoso con descuento de stock, rechazo `...0002` con orden `PENDING` y stock intacto, y reintento; mis órdenes, `PAID → SHIPPED → DELIVERED`, transición inválida y cancelación con restitución de stock).

```powershell
# Con el backend corriendo contra una BD limpia:
powershell -ExecutionPolicy Bypass -File scripts\e2e-checkpoints.ps1
# (Opcional) recrea la BD `shop` antes:
powershell -ExecutionPolicy Bypass -File scripts\e2e-checkpoints.ps1 -ResetDb
```

Resultado del cierre (2026-11-22): **57/57 aserciones en verde**. Las capturas del flujo en la UI se generan con [`scripts/capture-screenshots.cjs`](../scripts/capture-screenshots.cjs) y se publican en [`docs/screenshots/`](screenshots).

### 7.3 Arnés E2E con Playwright

Además del script PowerShell, el frontend incluye un arnés autocontenido que
levanta el stack que necesita sin intervención manual
([`playwright.config.ts`](../frontend/playwright.config.ts)):

| Elemento | Configuración |
|----------|---------------|
| Backend | `node e2e/run-backend.cjs` arranca Spring Boot con el perfil `h2` en `127.0.0.1:8081` ([`e2e-env.ts`](../frontend/e2e/e2e-env.ts)) |
| Frontend | `npm run build && npm run preview -- --port 4173 --strictPort` |
| Reutilización | `reuseExistingServer` activo fuera de CI; en CI levanta servidores propios |
| Timeouts | 240 s para el arranque del backend; 60 s por test y 10 s por aserción |
| Paralelismo | `workers: 1` y `fullyParallel: false` (los specs comparten la misma BD en memoria) |
| Evidencia | `trace`, `screenshot` y `video` conservados solo al fallar |

```bash
cd frontend
npm run test:e2e       # Playwright (Chromium) contra el arnés anterior
npm run test:e2e:ui    # modo interactivo
```

Los 5 specs (`auth`, `catalog`, `cart`, `checkout`, `admin`) cubren por dominio
los mismos flujos que los puntos de control de
[`scripts/e2e-checkpoints.ps1`](../scripts/e2e-checkpoints.ps1).

## 8. Riesgos y mitigaciones

| Riesgo | Mitigación |
|--------|-----------|
| PostgreSQL no instalado en la máquina de sustentación | Perfil `h2` en memoria (`--spring.profiles.active=h2`), **ya configurado** en `application.yml` y con H2 en `pom.xml` |
| Sobreventa por compras concurrentes | Bloqueo pesimista **implementado**: `findByCartIdForUpdate` y `findByIdForUpdate` (`PESSIMISTIC_WRITE`) en el checkout; la validación de stock ocurre dentro del bloqueo y `CheckoutServiceTest` cubre el caso de stock insuficiente. **Regla global de concurrencia:** todo lock de producto se toma en **orden ascendente de id** para que dos transacciones que tocan los mismos productos nunca esperen locks en orden inverso (deadlock); el carrito se bloquea una sola vez al inicio (`CartRepository.findByUserIdForUpdate`). La matriz de pruebas de concurrencia [`StockConcurrencyIntegrationTest`](../backend/src/test/java/com/ingesoft/shop/service/StockConcurrencyIntegrationTest.java) verifica: dos checkouts concurrentes sobre el mismo producto (un solo éxito, stock nunca negativo), checkout concurrente con cancelación admin (stock final = inicial) y add-to-cart concurrente (no decrementa stock). |
| Alcance que crece en la sustentación | El MVP está acotado; mejoras (gateway real, Docker, despliegue) se documentan como roadmap, no se implementan |
| Diferencia de versiones JDK/Node | Maven wrapper en backend + `engines` en `package.json` + requisitos en README |

## 9. Cierre: verificación E2E y evidencias visuales

### 9.1 Ejecución end-to-end desde BD limpia

- **Método:** [`scripts/e2e-checkpoints.ps1`](../scripts/e2e-checkpoints.ps1) contra una BD `shop` recreada desde cero (Flyway re-migra V1+V2), con el backend corriendo en su perfil por defecto.
- **Cobertura:** 57 aserciones que recorren los cinco puntos de control:
  - **CP-1** — registro (201/409), login, `GET /users/me`, ruta admin denegada (403).
  - **CP-2** — catálogo (8 productos del seed, búsqueda, detalle), CRUD admin completo (crear, actualizar, stock, soft delete → 404 en público).
  - **CP-3** — carrito: agregar, acumular, cambiar cantidad, subtotal derivado, persistencia ante re-lectura, `INSUFFICIENT_STOCK` (409).
  - **CP-4** — checkout exitoso (201, `PAID`, stock 25→24, carrito vacío), rechazo con tarjeta `...0002` (402 `PAYMENT_DECLINED`, stock intacto, orden `PENDING` visible en admin) y reintento exitoso (201).
  - **CP-5** — mis órdenes (listado + detalle + aislamiento 404), admin `PAID → SHIPPED → DELIVERED`, transición inválida (409 `ORDER_STATUS_INVALID`) y cancelación `PAID → CANCELLED` con restitución de stock (24→25).
- **Resultado del cierre (2026-11-22): 57/57 aserciones en verde.**

### 9.2 Capturas del flujo (`docs/screenshots/`)

Generadas sobre la UI real (backend + frontend corriendo) por
[`scripts/capture-screenshots.cjs`](../scripts/capture-screenshots.cjs).
Metadatos de generación (fecha, versión y referencia git) en
[`manifest.json`](screenshots/manifest.json):

| # | Pantalla | Evidencia |
|---|----------|-----------|
| 01 | [Catálogo](screenshots/01-catalogo.png) | Grid público paginado (8 productos del seed) |
| 02 | [Detalle de producto](screenshots/02-detalle-producto.png) | Precio, stock, «Agregar al carrito» |
| 03 | [Login](screenshots/03-login.png) | Formulario + cuentas demo |
| 04 | [Carrito](screenshots/04-carrito.png) | Ítems, cantidades, subtotal |
| 05 | [Checkout (formulario)](screenshots/05-checkout-form.png) | Dirección + pago + resumen |
| 06 | [Checkout (éxito)](screenshots/06-checkout-exito.png) | Orden `PAID` creada |
| 07 | [Checkout (rechazado)](screenshots/07-checkout-rechazado.png) | `PAYMENT_DECLINED` con reintento |
| 08 | [Mis órdenes](screenshots/08-mis-ordenes.png) | Historial con insignias de estado |
| 09 | [Detalle de orden](screenshots/09-detalle-orden.png) | Ítems, totales, pago |
| 10 | [Perfil](screenshots/10-perfil.png) | Datos personales |
| 11 | [Admin: productos](screenshots/11-admin-productos.png) | CRUD + stock + desactivación |
| 12 | [Admin: órdenes](screenshots/12-admin-ordenes.png) | Filtros + transiciones de estado |
| 13 | [Swagger UI](screenshots/13-swagger.png) | API documentada interactivamente |
