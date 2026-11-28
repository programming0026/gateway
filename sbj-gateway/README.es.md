# sbj-gateway

🌐 **Idioma: Español** | [English](README.md)

## Introducción

`sbj-gateway` es un API gateway reactivo construido con Spring Cloud Gateway. Sus rutas se almacenan en una tabla MySQL (no en archivos de configuración) y cada petición pasa por reglas de IP (CIDR allow/deny), rate limit, validación de headers obligatorios y autenticación antes de enrutarse. El CRUD de las tablas de reglas vive en el proyecto **admin-gateway**; este proyecto solo las consulta.

## Requisitos

- Java 21
- Maven 3.9+
- MySQL con la base de datos `gateway-db`
- Redis (contadores compartidos del rate limiter)

## Instalación

1. Crear las tablas con el proyecto Liquibase `../sbj-gateway-db` (`start-all` lo hace, o `docker compose run --rm liquibase` allí). Las estructuras de abajo son las que este proyecto espera; las mantiene admin-gateway:

```sql
CREATE TABLE rate_limit (
    rate_limit_id  BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_name     VARCHAR(100) NOT NULL UNIQUE,  -- mismo valor que route.name
    replenish_rate INT          NOT NULL,         -- tokens agregados por segundo
    burst_capacity INT          NOT NULL,         -- tamaño máximo del bucket
    active         BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP
);
```

   `route_name` vincula cada límite con una ruta (una ruta por proyecto). Las rutas sin fila activa usan el límite por defecto.

```sql
CREATE TABLE route_security (
    route_security_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_name        VARCHAR(100) NOT NULL UNIQUE,  -- mismo valor que route.name
    auth_mode         VARCHAR(20)  NOT NULL,         -- NONE | API_KEY | JWT | API_KEY_OR_JWT
    jwt_algorithm     VARCHAR(10)  NULL,             -- HS256 | RS256 (modos JWT)
    jwt_key           TEXT         NULL,             -- secreto HS256 o llave pública PEM RS256
    active            BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE api_key (
    api_key_id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_name          VARCHAR(100) NOT NULL,       -- ruta para la que es válida la key
    key_hash            CHAR(64)     NOT NULL,       -- SHA-256 de la key en hexadecimal minúscula
    expiration_datetime DATETIME     NULL,           -- NULL = no expira
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_api_key_route_hash (route_name, key_hash)
);
```

   Para crear una API key, genera un valor aleatorio, entrégalo al cliente y guarda solo su hash: `echo -n "<key>" | sha256sum`.

```sql
CREATE TABLE ip_range_rule (
    ip_range_rule_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_name       VARCHAR(100) NULL,       -- mismo valor que route.name; NULL = todas las rutas
    cidr             VARCHAR(50)  NOT NULL,   -- 10.0.0.0/8, 2001:db8::/32 o una IP
    rule_type        VARCHAR(10)  NOT NULL,   -- ALLOW | DENY
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE required_header (
    required_header_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_name         VARCHAR(100) NULL,     -- mismo valor que route.name; NULL = todas las rutas
    header_name        VARCHAR(100) NOT NULL, -- no distingue mayúsculas
    value_pattern      VARCHAR(255) NULL,     -- regex opcional que debe cumplir todo el valor
    active             BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP
);
```
   Una regla con `route_name` `NULL` o vacío aplica a todas las rutas. En `ip_range_rule`: `DENY` siempre gana; si la ruta tiene sus propias reglas `ALLOW`, la IP debe coincidir con alguna; si no, aplican las `ALLOW` globales (si existen); sin reglas aplicables la IP se permite. Para bloquear una sola IP, agrega una regla `DENY` global con esa IP (una IP sola es un rango de una dirección). Si vienes de una versión con la tabla `blocklist`, ejecuta `scripts/migrations/V1__blocklist_to_ip_range_rule.sql`.

2. Ajustar `spring.r2dbc.*` y `spring.data.redis.*` en `src/main/resources/application.properties`.
3. Compilar y ejecutar:

```bash
mvn clean verify
mvn spring-boot:run
```

### Docker

`docker-compose.yml` levanta el gateway, MySQL 8.4 y Redis 7. MySQL arranca vacío: las tablas las crea Liquibase (`../sbj-gateway-db`), que `start-all` ejecuta antes de levantar el gateway. `start-all -Sample` agrega además una ruta de ejemplo **solo para desarrollo** (`/get`). Las rutas de ejemplo empiezan **sin seguridad** (abiertas): protégelas en la consola, página **Security**, y crea sus llaves en **API keys**. Sin `start-all`, ejecuta `docker compose run --rm liquibase` en `../sbj-gateway-db` cuando MySQL esté arriba; si no, el gateway no tiene tablas.

```bash
docker compose up --build -d
curl http://localhost:8080/get
```

Para recrear la base de datos desde cero: `docker compose down -v`. El compose no trae contraseñas propias: salen del `.env` de la carpeta raíz (`MYSQL_ROOT_PASSWORD`, ver `../.env.example`); sobrescríbelas con `MYSQL_ROOT_PASSWORD` (por ejemplo en un archivo `.env`).

Propiedades del rate limiter: `gateway.rate-limit.default-replenish-rate` (por defecto 10 peticiones/segundo), `gateway.rate-limit.default-burst-capacity` (por defecto 20) y `gateway.rate-limit.config-cache-seconds` (por defecto 30; tiempo que se cachea la tabla `rate_limit`, así los cambios de admin-gateway aplican sin reiniciar).

Las llaves JWT de `route_security.jwt_key` se guardan **cifradas** (`enc:v1:...`, AES-256-GCM) por sbj-admin-gateway; el gateway las descifra con la contraseña `JWT_KEY_ENCRYPTION_PASSWORD` (`gateway.security.jwt-key-encryption-password`), que debe ser la misma, y no arranca sin ella. Una llave que una versión anterior guardó en texto plano se sigue leyendo tal cual.

Propiedades de seguridad: `gateway.security.default-auth-mode` (`NONE` o `API_KEY`; modo de las rutas sin fila en `route_security`, por defecto `NONE`), `gateway.security.config-cache-seconds` (por defecto 30) y `gateway.security.jwt-clock-skew-seconds` (tolerancia para `exp`/`nbf`, por defecto 30).

Las reglas CIDR y de headers se cachean como las demás tablas: `gateway.ip-range.cache-seconds` y `gateway.header-validation.cache-seconds` (ambas por defecto 30, así que un cambio puede tardar ese tiempo en aplicar).

Puerto de gestión: el actuator corre en su propio puerto (`management.server.port=8081`) y expone solo `health`, `info` y `gateway` (`POST /actuator/gateway/refresh` recarga las rutas desde la base de datos; [sbj-admin-gateway](../sbj-admin-gateway) lo llama después de cada cambio de rutas). El compose **no publica** el puerto 8081, por lo que solo es accesible dentro de la red de Docker; nunca lo expongas a internet. La administración (CRUD) de todas las tablas de este gateway vive en `sbj-admin-gateway`.

Propiedad opcional: `gateway.ip-filter.trust-forwarded-header=true` hace que el gateway use el último valor de `X-Forwarded-For` como IP del cliente. Actívala solo detrás de un proxy que sobrescriba ese header.

## Documentación de Swagger

No aplica: el gateway no expone endpoints REST propios. Cuando se agregue un servicio, debe documentarse con Swagger/OpenAPI.

## Arquitectura

- `GatewayFilter` (filtro global, máxima prioridad) obtiene la IP del cliente con `ClientIpResolver` y aplica las reglas de abajo, en orden.
- Reglas de IP (filtrado CIDR): `GatewayFilter` pregunta a `IpRangeService` si la IP del cliente puede consumir la ruta, usando la tabla `ip_range_rule`. Los rangos usan notación CIDR (IPv4 e IPv6; una IP sola es un rango de una dirección), pueden ser globales o por ruta, y pueden **denegar** o **permitir**: un deny siempre gana y, cuando aplican reglas allow, la IP debe estar dentro de alguna. Solo se interpretan IP literales (nunca se resuelve un nombre de host, porque con `trust-forwarded-header` el texto viene de un header del cliente). Si hay reglas aplicables y la IP falta o está mal formada se rechaza con `403`; si no se pueden cargar las reglas, con `503` (fail closed).
- Rate limiting: después de validar la IP, `GatewayFilter` pide a `RateLimiterService` un token del bucket identificado por **ruta + IP del cliente**, así un cliente ruidoso no afecta a otros proyectos. El token bucket se ejecuta en Redis (script Lua `src/main/resources/scripts/request_rate_limiter.lua`), por lo que los contadores se comparten entre todas las instancias del gateway. El límite de cada ruta sale de la tabla `rate_limit` (solo lectura aquí, la administra admin-gateway). Al excederlo se devuelve `429` con los headers `X-RateLimit-*`. Si Redis falla, la petición se permite (fail open).
- Validación de headers: después del rate limit, `HeaderValidationService` revisa los headers obligatorios de la ruta más los globales (tabla `required_header`). Un header debe estar presente y no vacío y, si la regla tiene `value_pattern`, todo el valor debe cumplir esa expresión regular (los valores de más de 1024 caracteres nunca coinciden, para acotar el costo del regex). Las fallas devuelven `400` indicando el header; si no se pueden cargar las reglas se rechaza con `503`. Una regla con regex inválido se sigue aplicando como "debe estar presente".
- Cuotas (`rate_limit.daily_quota` / `monthly_quota`, `V7__quotas.sql`): después de la autenticación, cada API key o subject de JWT puede limitarse a un número de peticiones por **día UTC** y por **mes UTC** en la ruta (el rate limit suaviza el tráfico; la cuota limita el total). `RedisQuotaServiceImpl` comprueba y consume ambos contadores de forma atómica en un script Lua (`scripts/quota.lua`); una petición rechazada no consume nada. Cada respuesta informa `X-Quota-Daily-Remaining` y `X-Quota-Monthly-Remaining`; cuando una cuota se agota la respuesta es `429` con `Retry-After` (segundos hasta el siguiente día o mes UTC). Solo las peticiones autenticadas tienen identidad, así que una ruta con autenticación `NONE` no tiene cuota; si Redis falla se permite. Los contadores viven en Redis (si Redis se reinicia sin persistencia se reinician).
- Cambios aplicados al instante: las reglas que el gateway guarda en caché 30 segundos (reglas de IP, rate limits, seguridad de rutas, headers obligatorios) se descartan cuando se refrescan las rutas. `ConfigRefreshListener` escucha `RefreshRoutesEvent` y llama a `refresh()` en cada servicio `CacheRefreshable` (`RefreshableCache` vacía su snapshot y la siguiente petición lo carga de nuevo), y sbj-admin-gateway pide ese refresco (`POST :8081/actuator/gateway/refresh`) después de cada cambio que confirma. Si no se puede pedir el refresco, las cachés igualmente expiran solas tras `*.cache-seconds`. Las API keys nunca se cachean.
- Endpoints de una ruta (`route.prefix` + tabla `route_endpoint`, `V8__route_endpoints.sql`): una ruta es un servicio (destino, prefijo, timeout, reintentos, circuit breaker, rate limit, seguridad, CORS...) y tiene endpoints: cada uno es un path (relativo al prefijo) con sus propios métodos y un interruptor de activo. Lo que no está listado responde 404. `PathRouteLocatorImpl` arma una ruta de Gateway por endpoint habilitado (path `prefix + endpoint.path`, sus métodos), **todas con el nombre de la ruta**, así que toda regla por nombre (rate limit, API keys, seguridad, cuotas, CORS...) aplica a todas y cuentan como una en los logs y métricas. Una ruta sin endpoints sigue usando su propio `path` y `methods` (la forma anterior); si no se pueden cargar los endpoints las rutas no se reconstruyen y el gateway conserva las que tiene (construirlas sin sus endpoints expondría todo el path).
- Prefijo de destino (`route.target_prefix`, cambio de esquema `gateway-010` de `sbj-gateway-db`): lo contrario de `strip_prefix`. Después de quitar el prefijo, el gateway antepone este path a lo que envía al servicio: prefijo `/jsonmock` + prefijo de destino `/api` hace que `/jsonmock/countries` llegue al servicio como `/api/countries`.
- Política propia por endpoint (`route_endpoint.auth_mode`, `replenish_rate`, `burst_capacity`, `identity_*`, `daily_quota`, `monthly_quota`; `V9__endpoint_policies.sql`): un endpoint puede fijar su propio modo de autenticación, límite por IP, límite por llamador y cuotas; lo que deja vacío usa la política de su ruta y comparte sus contadores. Lo que sí fija tiene contadores propios (las llaves de Redis usan `ruta/<endpointKey>`, un hash corto del path y los métodos del endpoint, así editar la ruta no los reinicia): el endpoint con más carga de un servicio puede tener un límite mayor, o uno pequeño, sin gastar el límite de los demás. El modo de un endpoint reemplaza solo el modo: la llave y el algoritmo de los JWT, y las API keys, son los de la ruta. El localizador pone la política en la metadata `endpoint-policy` de la ruta y `GatewayFilter` la lee, por lo que no hay consulta extra por petición.
- Varios paths por ruta (la forma anterior, un `path` separado por comas): el `path` de una ruta puede listar varios patrones Ant separados por comas (`/placeholder/posts/**,/placeholder/comments/**`), así la ruta expone solo esos paths de un servicio y todo lo demás responde 404 (un único `/prefijo/**` expondría todo lo que ofrece el servicio). `RouteOptionsUtils.parsePaths` los separa. Spring Cloud Gateway registra la política CORS de una ruta solo bajo su primer patrón, por lo que `PathRouteLocatorImpl` agrega los demás patrones a las configuraciones CORS globales (y los quita en la siguiente construcción).
- CORS (tabla `cors_rule`, `V6__cors_rule.sql`): qué páginas web pueden llamar una ruta desde un navegador. La regla de una ruta reemplaza la regla para todas las rutas (`route_name` NULL); una ruta con ninguna no se modifica. `PathRouteLocatorImpl` pone la política en la metadata `cors` de cada ruta, que es lo que Spring Cloud Gateway convierte en la respuesta a los preflight (`200` con las cabeceras `Access-Control-*`, o `403` si el origen, método o headers no están permitidos) y en las cabeceras CORS de las demás peticiones (una petición de un origen no permitido se rechaza con `403`); las cabeceras del destino se reemplazan (`DedupeResponseHeader`). La API de administración pide al gateway recargar sus rutas después de cada cambio, así que se aplica de inmediato. Notas: Spring responde los preflight **antes del filtro del gateway**, por lo que las reglas de IP, el rate limit y la autenticación no se les aplican; una ruta sin regla CORS responde sus preflight con un `200` vacío (el destino nunca los ve); nunca se permiten credenciales junto con el origen `*`. Las rutas restringidas a ciertos métodos también coinciden con `OPTIONS` (para que el preflight encuentre la ruta); cualquier otro `OPTIONS` sobre ellas responde `404`.
- Observabilidad (`GatewayObservabilityService`, invocado por `GatewayFilter`): cada petición recibe un correlation id (`X-Correlation-Id`: el del cliente si cumple `[A-Za-z0-9._-]{1,64}`, si no un UUID) que se devuelve en la respuesta y se envía al servicio destino; una línea de access log por petición va al logger `gateway.access` (método, path sin query string, ruta, status, duración, IP, identidad, correlation id); y las métricas de Micrometer se exponen en formato Prometheus en `http://<host>:8081/actuator/prometheus` (puerto de management, no publicado por el compose): `gateway_http_requests_seconds` (tags route, method, status) y `gateway_rejections_total` (tags route, reason = IP_RULES, RATE_LIMIT, HEADERS, AUTHENTICATION, IDENTITY_RATE_LIMIT). Las peticiones que no coinciden con ninguna ruta no llegan al filtro, por lo que no se registran ni se cuentan.
- Rate limit por identidad: después de la autenticación, si la ruta tiene `identity_replenish_rate`/`identity_burst_capacity` en `rate_limit`, cada llamador autenticado (API key, o el subject del JWT = client id OAuth) tiene su propio bucket (`IdentityUtils` construye la identidad; nunca contiene la credencial), así los clientes detrás de la misma IP (NAT, proxy) no comparten límite. Excedido: 429; si Redis falla se permite. Las bases creadas antes necesitan `scripts/migrations/V3__rate_limit_identity.sql`.
- Autenticación: después de la validación de headers, `GatewayFilter` pide a `AuthenticationService` autenticar la petición según el modo de la ruta (tabla `route_security`): `NONE`, `API_KEY` (header `X-API-Key`), `JWT` (header `Authorization: Bearer <token>`) o `API_KEY_OR_JWT` (se usa la API key si viene su header; si no, el JWT). Las API keys se guardan con hash (SHA-256) y ligadas a una ruta, por lo que una key de un proyecto no sirve en otro; pueden expirar y se consultan en la BD en cada petición, así que revocarlas es inmediato. Los JWT se verifican con el algoritmo y la llave (secreto HS256 o llave pública RS256) configurados **por ruta**, de modo que cada proyecto firma con su propia llave; el algoritmo del header del token debe coincidir con el de la ruta (evita `alg=none` y confusión de algoritmos), la firma debe ser válida y el claim `exp` es obligatorio y se valida (`nbf` también si viene). Los fallos devuelven `401`; si no se puede comprobar la configuración o las credenciales se rechaza con `503` (fail closed). La autenticación también se ejecuta cuando no se puede determinar la IP del cliente. Si un JWT trae el claim `routes` (los tokens emitidos por [sbj-gateway-security](../sbj-gateway-security) lo traen), la ruta que se llama debe estar en él; si no, la petición se rechaza con `401`. Los tokens sin ese claim (de cualquier otro emisor) no se ven afectados.
- `GlobalExceptionHandler` (un `WebExceptionHandler`, porque `@RestControllerAdvice` no captura excepciones lanzadas en filtros del gateway) convierte `ServicioException` (mensaje + código HTTP), `ResponseStatusException` y cualquier otro error en un `ErrorResponseDto` JSON. Los errores inesperados devuelven un mensaje genérico.
- `PathRouteLocatorImpl` construye las rutas desde la tabla `route`; `GatewayRouteService.refreshRoutes()` las recarga. Cada ruta tiene opciones (las interpreta `RouteOptionsUtils`): `enabled` (una ruta deshabilitada no se carga: 404), `methods` (separados por coma; otros métodos no coinciden con la ruta: 404), `strip_prefix` (segmentos iniciales del path que se quitan antes de reenviar) y `response_timeout_ms` (metadata `response-timeout` de la ruta). Las bases creadas antes de estas columnas necesitan `scripts/migrations/V2__route_options.sql`.
  Opciones de resiliencia por ruta (`V5__route_resilience.sql`): `retries` (0-5) reintenta un **GET, HEAD u OPTIONS** fallido (502, 503, 504 o error de conexión, con un backoff exponencial corto; los demás métodos nunca se reintentan, para no cobrar dos veces un pago) y `circuit_breaker_enabled` protege el destino con un circuit breaker de Resilience4j (con el nombre de la ruta): 500, 502, 503, 504 y los timeouts cuentan como fallos, y cuando `gateway.resilience.failure-rate-threshold` (50 %) de las últimas `sliding-window-size` (20) llamadas fallan, con al menos `minimum-calls` (10), el gateway responde `503` de inmediato durante `wait-seconds-in-open` (30 s) y luego vuelve a intentar. El circuito envuelve los reintentos (una petición reintentada cuenta como una llamada) y su límite de tiempo es `timeout-seconds` (300), así que el timeout real de una ruta es su `response_timeout_ms`.

## Diagramas

### Diagrama de clases

```mermaid
classDiagram
    class GatewayFilter
    class ClientIpResolver {
        <<interface>>
    }
    class ClientIpResolverImpl
    class RateLimiterService {
        <<interface>>
    }
    class RedisRateLimiterServiceImpl
    class RateLimitConfigService {
        <<interface>>
    }
    class RateLimitConfigServiceImpl
    class RateLimitRepository {
        <<interface>>
    }
    class RateLimit
    class AuthenticationService {
        <<interface>>
    }
    class AuthenticationServiceImpl
    class RouteSecurityConfigService {
        <<interface>>
    }
    class RouteSecurityConfigServiceImpl
    class ApiKeyService {
        <<interface>>
    }
    class ApiKeyServiceImpl
    class JwtValidator {
        <<interface>>
    }
    class NimbusJwtValidatorImpl
    class RouteSecurity
    class ApiKey
    class AuthMode {
        <<enumeration>>
    }
    class JwtAlgorithm {
        <<enumeration>>
    }
    class IpRangeService {
        <<interface>>
    }
    class IpRangeServiceImpl
    class HeaderValidationService {
        <<interface>>
    }
    class HeaderValidationServiceImpl
    class CidrUtils
    class IpRangeRule
    class RequiredHeader
    class IpRuleType {
        <<enumeration>>
    }
    class ServicioException
    class GlobalExceptionHandler
    class ErrorResponseDto {
        <<record>>
    }
    GatewayFilter --> ClientIpResolver
    GatewayFilter --> RateLimiterService
    GatewayFilter --> IpRangeService
    GatewayFilter --> HeaderValidationService
    IpRangeServiceImpl ..|> IpRangeService
    IpRangeServiceImpl ..> CidrUtils
    IpRangeServiceImpl ..> IpRangeRule
    IpRangeRule --> IpRuleType
    HeaderValidationServiceImpl ..|> HeaderValidationService
    HeaderValidationServiceImpl ..> RequiredHeader
    GatewayFilter --> AuthenticationService
    AuthenticationServiceImpl ..|> AuthenticationService
    AuthenticationServiceImpl --> RouteSecurityConfigService
    AuthenticationServiceImpl --> ApiKeyService
    AuthenticationServiceImpl --> JwtValidator
    RouteSecurityConfigServiceImpl ..|> RouteSecurityConfigService
    ApiKeyServiceImpl ..|> ApiKeyService
    NimbusJwtValidatorImpl ..|> JwtValidator
    RouteSecurityConfigServiceImpl ..> RouteSecurity
    ApiKeyServiceImpl ..> ApiKey
    RouteSecurity --> AuthMode
    RouteSecurity --> JwtAlgorithm
    RedisRateLimiterServiceImpl ..|> RateLimiterService
    RedisRateLimiterServiceImpl --> RateLimitConfigService
    RateLimitConfigServiceImpl ..|> RateLimitConfigService
    RateLimitConfigServiceImpl --> RateLimitRepository
    RateLimitRepository ..> RateLimit
    GatewayFilter ..> ServicioException : lanza
    ClientIpResolverImpl ..|> ClientIpResolver
    GlobalExceptionHandler ..> ServicioException : maneja
    GlobalExceptionHandler ..> ErrorResponseDto : escribe
```

### Diagrama de secuencia

```mermaid
sequenceDiagram
    participant C as Cliente
    participant F as GatewayFilter
    participant D as MySQL
    participant R as Redis
    participant H as GlobalExceptionHandler
    participant T as Servicio destino
    C->>F: Petición
    F->>D: reglas de IP (CIDR allow/deny)
    D-->>F: permitida / denegada
    alt denegada
        F-->>H: ServicioException(403)
        H-->>C: 403 error JSON
    else permitida
        F->>R: consume token (ruta + ip)
        R-->>F: permitido / excedido (429)
        F->>D: headers obligatorios (400 si falta)
        F->>D: lee seguridad de la ruta / API key
        D-->>F: ¿credenciales válidas? (401 si no)
        F->>T: Enruta la petición
        T-->>C: Respuesta
    end
```

## Autor

Java Universe
