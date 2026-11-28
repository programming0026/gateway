# sbj-admin-gateway

🌐 **Idioma: Español** | [English](README.md)

## Introducción

`sbj-admin-gateway` es la API de administración de [sbj-gateway](../sbj-gateway). Es dueña del CRUD de las tablas que lee el gateway, de modo que su comportamiento (rutas, reglas de IP, rate limits, autenticación, API keys y headers obligatorios) se puede cambiar sin volver a desplegarlo:

| Recurso | Ruta | Tabla |
|---|---|---|
| Cuotas: parte del rate limit (`dailyQuota`, `monthlyQuota`) | `/api/admin/gateway/rate-limits` | `rate_limit` |
| Reglas CORS | `/api/admin/gateway/cors-rules` | `cors_rule` |
| Auditoría (solo lectura) | `/api/admin/gateway/audit-logs` | `audit_log` |
| Rutas (varios paths separados por comas, habilitada, métodos permitidos, segmentos a quitar, timeout de respuesta, reintentos, circuit breaker) | `/api/admin/gateway/routes` | `route` |
| Reglas de rango de IP (CIDR allow/deny) | `/api/admin/gateway/ip-range-rules` | `ip_range_rule` |
| Rate limits | `/api/admin/gateway/rate-limits` | `rate_limit` |
| Seguridad de ruta (ninguna / API key / JWT) | `/api/admin/gateway/route-securities` | `route_security` |
| API keys | `/api/admin/gateway/api-keys` | `api_key` |
| Headers obligatorios | `/api/admin/gateway/required-headers` | `required_header` |

Todos los recursos soportan `GET` (lista paginada, filtro opcional `routeName`), `GET /{id}`, `POST`, `PUT /{id}` y `DELETE /{id}`.

> **Cambio incompatible:** los endpoints anteriores de rutas (`/route/create`, `/route/update/{id}`, `/route/delete/{id}`) se reemplazaron por el estilo REST de arriba.

## Requisitos

- Java 21
- Maven 3.9+
- La base de datos MySQL `gateway-db` con las tablas de sbj-gateway (`sbj-gateway-db` (Liquibase)). Este proyecto **no** crea ni modifica tablas (`ddl-auto=none`).
- Un sbj-gateway en ejecución si quieres que los cambios de rutas se apliquen de inmediato (opcional).

## Instalación

Configuración (variables de entorno):

| Variable | Por defecto | Significado |
|---|---|---|
| `ADMIN_PASSWORD` | ninguna | Contraseña del **primer** administrador, que se crea cuando no hay usuarios. Con usuarios existentes se ignora (ver *Usuarios de la consola*). Sin usuarios y sin ella la aplicación no arranca |
| `ADMIN_USER` | `admin` | Nombre del primer administrador |
| `MYSQL_SERVER` / `MYSQL_PORT` | `localhost` / `3306` | Host y puerto de la base de datos |
| `MYSQL_USER` / `MYSQL_ROOT_PASSWORD` | `root` / vacío | Credenciales de la base de datos |
| `GATEWAY_REFRESH_URL` | vacío (desactivado) | Endpoint del gateway que recarga sus rutas, p. ej. `http://sbj-gateway:8081/actuator/gateway/refresh` |
| `ADMIN_CORS_ORIGINS` | vacío (CORS desactivado) | Lista de orígenes permitidos separada por comas |

```bash
export ADMIN_PASSWORD='cambiame'
mvn clean verify
mvn spring-boot:run          # http://localhost:9090
```

### Docker

Levanta primero el stack de sbj-gateway (crea la red `sbj-gateway_default` y la base de datos) y después:

```bash
docker compose up --build -d
```

El compose no trae contraseñas propias: lee `ADMIN_USER`, `ADMIN_PASSWORD` y `MYSQL_ROOT_PASSWORD` del `.env` de la carpeta raíz (copia `../.env.example`). A mano: `docker compose --env-file ../.env up --build -d`.

### Ejemplo rápido

```bash
# crear una ruta (el gateway recarga sus rutas enseguida)
curl -u admin:<ADMIN_PASSWORD> -H "Content-Type: application/json" \
  -d '{"name":"project-a","path":"/project-a/**","uri":"http://project-a:8080"}' \
  http://localhost:9090/api/admin/gateway/routes

# generar una API key para esa ruta (el valor de la key se muestra SOLO en esta respuesta)
curl -u admin:<ADMIN_PASSWORD> -H "Content-Type: application/json" \
  -d '{"routeName":"project-a"}' http://localhost:9090/api/admin/gateway/api-keys

# exigir API keys en esa ruta
curl -u admin:<ADMIN_PASSWORD> -H "Content-Type: application/json" \
  -d '{"routeName":"project-a","authMode":"API_KEY"}' http://localhost:9090/api/admin/gateway/route-securities
```

## Documentación de Swagger

- Swagger UI: `http://localhost:9090/swagger-ui.html`
- Documento OpenAPI: `http://localhost:9090/v3/api-docs`

La documentación es pública; para llamar a los endpoints desde Swagger UI presiona **Authorize** e ingresa las credenciales del administrador (HTTP Basic).

## Arquitectura

- **Seguridad:** Spring Security con HTTP Basic y los usuarios de la base de datos (`admin_user`, BCrypt, roles `ADMIN` y `USER`, sin sesión; ver *Usuarios de la consola*). Solo son públicos el health check, `info` y la documentación de la API. El actuator expone únicamente `health` e `info`.
- **Capas:** `controller` (REST + Swagger) → `service` (reglas y transacciones) → `repository` (Spring Data JPA) → `model` (entidades). Las peticiones y respuestas son records en `dto`; ninguna entidad sale por la API.
- **Consistencia:** las reglas se vinculan a una ruta por su `name`. `RouteReferenceService` verifica que la ruta exista al crear una regla y evita renombrar o borrar una ruta a la que todavía hacen referencia otras reglas (`409`). Una ruta solo puede tener un rate limit y una configuración de seguridad (`409`).
- **API keys:** el servidor genera la key (`sbj_` + 256 bits aleatorios), guarda solo su hash SHA-256 (el mismo que calcula sbj-gateway a partir del header `X-API-Key`) y devuelve el valor **una sola vez**, en la respuesta de la creación. Las keys se pueden desactivar, expirar o borrar. Después nunca se devuelve ni la key ni su hash.
- **Las llaves JWT se guardan cifradas** (AES-256-GCM, formato `enc:v1:` + Base64) con la contraseña `JWT_KEY_ENCRYPTION_PASSWORD`, que no está en la base de datos: quien pueda leer `route_security` no puede leer las llaves. Se cifran y no se les aplica un hash porque el gateway necesita el secreto HS256 original para comprobar cada firma. La aplicación no arranca sin esa contraseña, y las llaves que una versión anterior guardó en texto plano se cifran al arrancar.
- **Llaves JWT:** se validan con las reglas que usa el gateway (HS256: al menos 32 caracteres; RS256: llave pública RSA en PEM de al menos 2048 bits). Son de solo escritura (las respuestas solo indican `jwtKeyConfigured`); al actualizar se conserva la llave guardada si no se envía otra y el algoritmo no cambia. Los modos que no usan JWT borran la llave.
- **Endpoints de una ruta:** `RouteRequestDto` acepta `prefix` y `endpoints` (cada uno con un `path` relativo al prefijo, `methods` y `enabled`). El path de la ruta se reconstruye con ellos (`prefix + path`, separados por comas, máximo 255 caracteres), los segmentos a quitar por defecto son los del prefijo, y reemplazar una ruta reemplaza todos sus endpoints (renombrar los mueve, borrar los elimina). Enviar `path` sin endpoints mantiene la forma anterior. `LegacyRouteMigrationRunner` convierte las rutas que solo tienen path a prefijo y endpoints cuando arranca la aplicación (solo si el path reconstruido es exactamente el antiguo, y una sola vez; `ADMIN_MIGRATE_LEGACY_ROUTES=false` lo desactiva).
- **Prefijo de destino** (`targetPrefix`, opcional, p. ej. `/api`): el gateway lo antepone al path que envía al servicio, después de quitar el prefijo. Con el prefijo `/jsonmock` y el prefijo de destino `/api`, `/jsonmock/countries` llega al servicio como `/api/countries`.
- **Política propia por endpoint:** cada endpoint de `endpoints` también puede llevar `authMode` (por ejemplo `NONE` para un endpoint público de una ruta que exige la API key) y `limits` (`replenishRate`/`burstCapacity` por IP, `identityReplenishRate`/`identityBurstCapacity` por API key o subject del JWT, `dailyQuota`, `monthlyQuota`). Una tasa y su burst se envían juntos; vacío = la política de la ruta. Se guarda con los endpoints (reemplazar una ruta los reemplaza) y el gateway la lee de la metadata de la ruta en la siguiente recarga, que el admin pide de inmediato.
- **Import de OpenAPI** (`/api/admin/gateway/openapi-previews` y `/openapi-imports`): crea rutas desde un documento OpenAPI 3.x / Swagger 2.0 (JSON o YAML) enviado como texto o descargado de una URL. El preview muestra qué se crearía y no cambia nada; el import crea las rutas que aún no existen, con la seguridad de API key y los headers obligatorios que pide el documento, todo o nada y con una sola recarga del gateway. Tres modos: `ENDPOINTS` (recomendado: **una ruta** cuyos endpoints son las operaciones del documento, así solo se expone lo que declara, con un solo rate limit, seguridad y CORS; las operaciones de un mismo path comparten endpoint, y una operación que necesita seguridad que el gateway no puede inferir tiene su propio endpoint, creado **deshabilitado**, mientras el resto de la ruta sigue protegido; cuando la ruta exige la API key, las operaciones que el documento deja públicas tienen un **endpoint público propio** (autenticación propia `NONE`), así siguen siendo públicas), `PER_API` (una ruta con comodín `/prefijo<basePath>/**` que expone todo lo que ofrece el servicio) o `PER_OPERATION` (una ruta por método y path, cada una con su propia seguridad y límites). El path público es `routePrefix + base path del servidor + path`; el prefijo se quita antes de llamar al servicio (`stripPrefix`), así el servicio recibe lo que describe el documento. Seguridad: una ruta que necesita seguridad que el documento no puede dar (una llave JWT, autenticación basic) se crea **deshabilitada**, nunca abierta; una ruta existente con el mismo path y métodos se omite (el import es repetible) y se avisa si una ruta con comodín se solapa con la nueva; máximo 200 rutas. URLs: solo http/https, nunca se siguen redirecciones, máximo 5 MB y 20 s, y se rechazan las direcciones loopback/privadas salvo `ADMIN_OPENAPI_ALLOW_PRIVATE_HOSTS=true` (valor por defecto del docker-compose de desarrollo; las direcciones link-local como el servicio de metadatos de la nube nunca se permiten). Se avisa cuando la llave va en otro header distinto de `X-API-Key`: el gateway solo lee ese.
- **Refresco del gateway:** cuando una ruta se crea, actualiza o borra, `RouteService` publica un `RouteChangedEvent`; `GatewayRefreshListener` lo atiende **después del commit** y hace un POST a `GATEWAY_REFRESH_URL` para que el gateway recargue sus rutas. Si no se puede llegar al gateway el cambio queda guardado y solo se registra una advertencia. Las reglas de IP, rate limits, seguridad de rutas y headers obligatorios piden el mismo refresco mediante `ConfigRefreshInterceptor` (el gateway descarta sus reglas en caché); las reglas CORS también pasan por `RouteChangedEvent`. Si no se puede pedir el refresco, el gateway igualmente ve el cambio cuando expira su caché corta (30 segundos por defecto). Las API keys se consultan en cada petición y no necesitan refresco.
- **Errores:** `GlobalExceptionHandler` convierte todo en un `ErrorResponseDto` (`ServicioException` conserva su estado; los errores de validación listan los campos; las violaciones de restricciones responden `409`; los errores inesperados responden un `500` genérico sin detalles).
- **Fechas:** todas las fechas y horas son UTC (el gateway compara las expiraciones de las API keys contra el reloj UTC).

## Diagramas

### Diagrama de clases

```mermaid
classDiagram
    class RouteController
    class IpRangeRuleController
    class RateLimitController
    class RouteSecurityController
    class ApiKeyController
    class RequiredHeaderController
    class RouteService {
        <<interface>>
    }
    class RouteServiceImpl
    class RouteReferenceService {
        <<interface>>
    }
    class RouteReferenceServiceImpl
    class IpRangeRuleService {
        <<interface>>
    }
    class RateLimitService {
        <<interface>>
    }
    class RouteSecurityService {
        <<interface>>
    }
    class ApiKeyService {
        <<interface>>
    }
    class RequiredHeaderService {
        <<interface>>
    }
    class RouteChangedEvent
    class GatewayRefreshListener
    class GatewayRefreshClient {
        <<interface>>
    }
    class RestClientGatewayRefreshClient
    class GlobalExceptionHandler
    class ServicioException
    class ErrorResponseDto {
        <<record>>
    }
    class AuthMode {
        <<enumeration>>
    }
    class JwtAlgorithm {
        <<enumeration>>
    }
    class IpRuleType {
        <<enumeration>>
    }
    RouteController --> RouteService
    IpRangeRuleController --> IpRangeRuleService
    RateLimitController --> RateLimitService
    RouteSecurityController --> RouteSecurityService
    ApiKeyController --> ApiKeyService
    RequiredHeaderController --> RequiredHeaderService
    RouteServiceImpl ..|> RouteService
    RouteServiceImpl --> RouteReferenceService
    RouteServiceImpl ..> RouteChangedEvent : publica
    IpRangeRuleService ..> RouteReferenceService
    RateLimitService ..> RouteReferenceService
    RouteSecurityService ..> RouteReferenceService
    ApiKeyService ..> RouteReferenceService
    RequiredHeaderService ..> RouteReferenceService
    RouteReferenceServiceImpl ..|> RouteReferenceService
    GatewayRefreshListener ..> RouteChangedEvent : atiende tras el commit
    GatewayRefreshListener --> GatewayRefreshClient
    RestClientGatewayRefreshClient ..|> GatewayRefreshClient
    GlobalExceptionHandler ..> ServicioException : maneja
    GlobalExceptionHandler ..> ErrorResponseDto : escribe
    RouteSecurityService ..> AuthMode
    RouteSecurityService ..> JwtAlgorithm
    IpRangeRuleService ..> IpRuleType
```

### Diagrama de secuencia: crear una ruta

```mermaid
sequenceDiagram
    participant A as Administrador
    participant C as RouteController
    participant S as RouteServiceImpl
    participant D as MySQL
    participant L as GatewayRefreshListener
    participant G as sbj-gateway
    A->>C: POST /api/admin/gateway/routes (HTTP Basic)
    C->>S: create(request)
    S->>D: ¿el nombre ya existe?
    S->>D: inserta la ruta (transacción)
    D-->>S: commit
    S-->>C: RouteDto
    C-->>A: 201 Created + Location
    S-)L: RouteChangedEvent (tras el commit)
    L->>G: POST /actuator/gateway/refresh
    G->>D: recarga las rutas
```

## Autor

Java Universe

## Usuarios de la consola

Los usuarios se guardan en la tabla `admin_user` (creada por `sbj-gateway-db`), con un hash BCrypt y un rol:

| Rol | Puede |
|-----|-------|
| `ADMIN` | todo, incluso crear, editar y borrar usuarios (`/api/admin/gateway/users`) |
| `USER` | administrar el gateway (rutas, reglas, llaves...) pero **no** los usuarios (403) |

- **Primer administrador:** si la tabla está vacía al arrancar, se crea con `ADMIN_USER` / `ADMIN_PASSWORD`. Después esas variables se ignoran: las contraseñas viven en la base de datos y se cambian desde la consola.
- **Cambiar la propia contraseña:** `POST /api/admin/gateway/users/change-password` es público (lo usa la pantalla de login): pide el usuario, la contraseña **actual** y la nueva (8-72 caracteres, distinta de la actual). Un usuario equivocado, una contraseña equivocada y un usuario desactivado responden el mismo `401`, así que no sirve para saber qué usuarios existen. **Los intentos fallidos están limitados:** 3 contraseñas incorrectas seguidas para un usuario (se cuentan juntos el login Basic y este endpoint; los usuarios que no existen también cuentan) lo bloquean 15 minutos, incluso con la contraseña correcta: `429` con `Retry-After`. Una contraseña correcta borra la cuenta. Ajustes: `ADMIN_MAX_FAILED_ATTEMPTS` (3) y `ADMIN_LOCKOUT_MINUTES` (15). Los contadores están en memoria (se pierden al reiniciar) y son por servidor, así que el servidor de seguridad tiene los suyos (`SECURITY_MAX_FAILED_ATTEMPTS`, `SECURITY_LOCKOUT_MINUTES`).
- **Reglas:** el nombre es único (sin distinguir mayúsculas) y no se puede cambiar; nadie puede borrarse ni desactivarse a sí mismo; el último administrador activo no se puede borrar, degradar ni desactivar (409). Un usuario desactivado no puede entrar.
- `GET /api/admin/gateway/users/me` dice a cualquier usuario autenticado su nombre y su rol (la consola lo usa para decidir qué mostrar).
- `sbj-gateway-security` lee la misma tabla, así que el usuario entra a las páginas de clientes OAuth y API keys con las mismas credenciales.
