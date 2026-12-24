# Configuración

Referencia única de todas las perillas configurables del sistema: variables de
entorno del backend, perfiles, variables del frontend y parámetros de negocio.
Responde: **¿qué se puede configurar y qué valor tiene por defecto?**

## Variables de entorno del backend

Convención `${VAR:default}` en [`application.yml`](../backend/src/main/resources/application.yml).
Copia [`backend/.env.example`](../backend/.env.example) como plantilla y expórtalas
en tu shell: **Maven no lee `.env` automáticamente**.

| Variable | Default | Descripción |
|----------|---------|-------------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/shop` | URL JDBC del datasource (perfil por defecto) |
| `DB_USERNAME` | `postgres` | Usuario de la base de datos |
| `DB_PASSWORD` | (vacío) | Contraseña de la base de datos |
| `JWT_SECRET` | (vacío) | Clave HMAC-SHA256 (≥ 32 bytes) para firmar los tokens. **El perfil por defecto exige un valor propio (fail-fast); el perfil `h2` trae un secreto de prueba** |
| `JWT_EXPIRATION_MS` | `7200000` | Expiración del token en milisegundos (2 h) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Orígenes permitidos por CORS, separados por coma |
| `HIBERNATE_FORMAT_SQL` | `false` | Formatea el SQL de Hibernate en el log (diagnóstico) |

### Bloque de exportación

```powershell
# Windows (cmd) — cargar backend\.env y arrancar
for /f "tokens=1,* delims==" %A in ('findstr /v /b ^# backend\.env') do set %A=%B
cd backend && mvnw.cmd spring-boot:run
```

```powershell
# Windows (PowerShell)
Get-Content backend\.env | ForEach-Object {
  if ($_ -match '^\s*([^#][^=]+)=(.*)$') {
    [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
  }
}
cd backend; .\mvnw.cmd spring-boot:run
```

```bash
# Linux / macOS
set -a && . ./backend/.env && set +a
cd backend && ./mvnw spring-boot:run
```

> `JWT_SECRET` debe tener al menos 32 bytes. Sin él, el perfil por defecto
> aborta el arranque de forma inmediata (fail-fast), en lugar de usar un
> secreto débil por omisión.

## Perfil `h2` (sin PostgreSQL)

Actívalo con `-Dspring-boot.run.profiles=h2` (o `npm run backend:h2`).

**Qué cambia:**

| Aspecto | Perfil por defecto | Perfil `h2` |
|---------|--------------------|-------------|
| Base de datos | PostgreSQL en `localhost:5432/shop` | H2 en memoria (`jdbc:h2:mem:shop`, `MODE=PostgreSQL`) |
| Variables requeridas | `JWT_SECRET` obligatoria | **Ninguna** |
| Secreto JWT | Del entorno | Secreto de prueba fijo |
| Consola H2 | No | `/h2-console` habilitada |
| Migraciones | `V1__init.sql` + `V2__seed.sql` | **Las mismas** migraciones |

**Por qué no requiere variables:** el perfil `h2` define su propia URL de
datasource, usuario `sa`, contraseña vacía y un secreto JWT de prueba dentro del
mismo `application.yml`, por lo que es autónomo. Sirve como plan B en máquinas
sin PostgreSQL y como base del arnés E2E.

## Frontend: `VITE_API_URL`

Define la URL base de la API que consume el cliente Axios.

| Variable | Default | Dónde se define |
|----------|---------|-----------------|
| `VITE_API_URL` | `http://localhost:8080/api` | [`frontend/src/api/client.ts`](../frontend/src/api/client.ts) (`import.meta.env.VITE_API_URL ?? 'http://localhost:8080/api'`) |

Ejemplo de `frontend/.env.local` (archivo local, no versionado):

```bash
VITE_API_URL=http://localhost:8090/api
```

> En el build de Docker el frontend fija `VITE_API_URL=/api`, de modo que la SPA
> llama al mismo origen y nginx proxea `/api` al backend: así no depende de CORS
> ni de puertos del host.

## Parámetros de negocio (no son variables de entorno)

Configurados directamente en [`application.yml`](../backend/src/main/resources/application.yml)
bajo la clave `checkout`:

| Parámetro | Valor | Efecto |
|-----------|-------|--------|
| `checkout.shipping-fee` | `5000.00` | Tarifa de envío fija sumada al subtotal. Se expone al frontend en `GET /api/checkout/config` |
| `checkout.card-declined-suffix` | `"0002"` | Las tarjetas cuyos dígitos terminan en este sufijo son rechazadas por el proveedor simulado (`402 PAYMENT_DECLINED`) |

Para cambiarlos, edita `application.yml`. Ninguno de los dos se externaliza a
variables de entorno en la versión actual.

## Puertos del monorepo

| Entorno | Backend | Frontend | Base de datos |
|---------|---------|----------|---------------|
| Desarrollo local | `8080` | `5173` (fijo, `strictPort`) | PostgreSQL `5432` |
| Desarrollo local (perfil `h2`) | `8080` | `5173` | H2 en memoria |
| Docker Compose | `8081` → contenedor `8080` | `5174` → nginx `80` | `5432` |
| E2E (Playwright) | `8081` | preview `4173` | H2 |

El puerto `5173` del frontend es **fijo** por contrato: el CORS del backend
apunta a `http://localhost:5173` por defecto
([`vite.config.ts`](../frontend/vite.config.ts), `strictPort: true`). Si cambias
el puerto del frontend, ajusta `CORS_ALLOWED_ORIGINS`.
