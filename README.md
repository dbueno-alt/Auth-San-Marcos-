# Auth San Marcos

Servicio Spring Boot independiente para registrar clientes, verificar credenciales y emitir JWT con el rol del usuario.

Este repositorio es propietario de las cuentas y sus datos en su propia base MySQL. Auth emite y renueva JWT para que Back autorice las operaciones de citas; Auth no guarda ni consulta citas.

## Requisitos

- Java 17 o superior.
- MySQL.

## Configuración local

El servicio usa el puerto `8081` y la base `conecta_auth` por defecto. Configura estas variables antes de iniciarlo:

- `AUTH_DB_URL`
- `AUTH_DB_USER`
- `AUTH_DB_PASSWORD`
- `JWT_SECRET` (Base64 y compartido con Back)
- `JWT_REFRESH_EXPIRATION_MS` (opcional; por defecto 604800000 ms, siete días)
- `APP_CORS_ALLOWED_ORIGIN` (por defecto `http://localhost:5173`)

No guardar contraseñas ni el secreto JWT en archivos versionados. Los usuarios de demostración se crean solo cuando el perfil `prod` no está activo.

## Ejecución en Windows

Desde esta carpeta, en PowerShell:

```text
.\mvnw.cmd spring-boot:run
```

## Entorno local con Docker Compose

Este servicio se puede levantar junto a su propia base MySQL. Desde esta carpeta:

```powershell
Copy-Item .env.example .env
```

Completa en `.env` `AUTH_DB_PASSWORD`, `AUTH_DB_ROOT_PASSWORD` y `JWT_SECRET`. Genera un secreto Base64 en PowerShell con:

```powershell
$bytes = [byte[]]::new(64)
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
[Convert]::ToBase64String($bytes)
$rng.Dispose()
```

Usa el mismo `JWT_SECRET` en el `.env` del servicio Back. Después ejecuta:

```powershell
docker compose up --build -d
docker compose ps
```

Auth queda disponible en `http://localhost:8081` y su MySQL local en `127.0.0.1:3307`. Los datos persisten en el volumen `auth-mysql-data`. La base y el volumen de Citas se levantan por separado desde el repositorio Back. Este Compose está pensado para desarrollo local; no publiques sus contraseñas de ejemplo.

Para detener los contenedores sin borrar la base:

```powershell
docker compose down
```

## Endpoints

- `POST /api/auth/registro`: crea una cuenta con rol `USER`.
- `POST /api/auth/login`: valida credenciales y devuelve un JWT.
- `POST /api/auth/renovar`: valida y rota el token de renovación para emitir un nuevo par de tokens.
- `GET /api/auth/health`: informa el estado del servicio.

Swagger UI está disponible en `http://localhost:8081/swagger-ui/index.html`.

El perfil `prod` lee las variables de conexión, JWT y CORS desde el entorno y limita el servicio a `127.0.0.1`.
