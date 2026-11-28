# sbj-gateway

🌐 **Language: English** | [Español](README.es.md)

## Introduction

`sbj-gateway` is a reactive API gateway built with Spring Cloud Gateway. Its routes are stored in a MySQL table (not in configuration files) and every request goes through IP rules (CIDR allow/deny), a rate limit, mandatory header validation and authentication before being routed. The CRUD of the rule tables lives in the **admin-gateway** project; this project only reads them.

## Requirements

- Java 21
- Maven 3.9+
- MySQL with the database `gateway-db`
- Redis (shared rate limit counters)

## Installation

1. Create the tables with the Liquibase project `../sbj-gateway-db` (`start-all` does it, or `docker compose run --rm liquibase` there). The structures below are the ones this project expects; they are maintained by admin-gateway:

```sql
CREATE TABLE rate_limit (
    rate_limit_id  BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_name     VARCHAR(100) NOT NULL UNIQUE,  -- same value as route.name
    replenish_rate INT          NOT NULL,         -- tokens added per second
    burst_capacity INT          NOT NULL,         -- maximum bucket size
    active         BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP
);
```

   `route_name` links each limit to a route (one route per project). Routes without an active row use the default limit.

```sql
CREATE TABLE route_security (
    route_security_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_name        VARCHAR(100) NOT NULL UNIQUE,  -- same value as route.name
    auth_mode         VARCHAR(20)  NOT NULL,         -- NONE | API_KEY | JWT | API_KEY_OR_JWT
    jwt_algorithm     VARCHAR(10)  NULL,             -- HS256 | RS256 (JWT modes)
    jwt_key           TEXT         NULL,             -- HS256 secret or RS256 PEM public key
    active            BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE api_key (
    api_key_id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_name          VARCHAR(100) NOT NULL,       -- route the key is valid for
    key_hash            CHAR(64)     NOT NULL,       -- lowercase hex SHA-256 of the key
    expiration_datetime DATETIME     NULL,           -- NULL = does not expire
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_api_key_route_hash (route_name, key_hash)
);
```

   To create an API key, generate a random value, give it to the client and store only its hash: `echo -n "<key>" | sha256sum`.

```sql
CREATE TABLE ip_range_rule (
    ip_range_rule_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_name       VARCHAR(100) NULL,       -- same value as route.name; NULL = every route
    cidr             VARCHAR(50)  NOT NULL,   -- 10.0.0.0/8, 2001:db8::/32 or a single IP
    rule_type        VARCHAR(10)  NOT NULL,   -- ALLOW | DENY
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE required_header (
    required_header_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    route_name         VARCHAR(100) NULL,     -- same value as route.name; NULL = every route
    header_name        VARCHAR(100) NOT NULL, -- case insensitive
    value_pattern      VARCHAR(255) NULL,     -- optional regex the whole value must match
    active             BOOLEAN      NOT NULL DEFAULT TRUE,
    creation_datetime     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    modification_datetime DATETIME NULL ON UPDATE CURRENT_TIMESTAMP
);
```
   A rule with a `NULL` or empty `route_name` applies to every route. For `ip_range_rule`: `DENY` always wins; if a route has its own `ALLOW` rules the IP must match one of them, otherwise the global `ALLOW` rules (if any) apply; with no applicable rule the IP is allowed. To block a single IP, add a global `DENY` rule with that IP (a plain IP is a range of one address). If you are upgrading from a version that had a `blocklist` table, run `scripts/migrations/V1__blocklist_to_ip_range_rule.sql`.

2. Adjust `spring.r2dbc.*` and `spring.data.redis.*` in `src/main/resources/application.properties`.
3. Build and run:

```bash
mvn clean verify
mvn spring-boot:run
```

### Docker

`docker-compose.yml` starts the gateway, MySQL 8.4 and Redis 7. MySQL starts empty: the tables are created by Liquibase (`../sbj-gateway-db`), which `start-all` runs for you before starting the gateway. `start-all -Sample` also adds a **development-only** sample route (`/get`). The sample routes start **without security** (open): protect them in the console, page **Security**, and create their keys in **API keys**. Without `start-all`, run `docker compose run --rm liquibase` in `../sbj-gateway-db` after MySQL is up, otherwise the gateway has no tables.

```bash
docker compose up --build -d
curl http://localhost:8080/get
```

To recreate the database from scratch: `docker compose down -v`. The compose file has no passwords of its own: they come from the `.env` of the root folder (`MYSQL_ROOT_PASSWORD`, see `../.env.example`); override them with `MYSQL_ROOT_PASSWORD` (e.g. in a `.env` file).

Rate limit properties: `gateway.rate-limit.default-replenish-rate` (default 10 requests/second), `gateway.rate-limit.default-burst-capacity` (default 20) and `gateway.rate-limit.config-cache-seconds` (default 30; how long the `rate_limit` table is cached, so changes made by admin-gateway apply without restarting).

The JWT keys of `route_security.jwt_key` are stored **encrypted** (`enc:v1:...`, AES-256-GCM) by sbj-admin-gateway; the gateway decrypts them with the password `JWT_KEY_ENCRYPTION_PASSWORD` (`gateway.security.jwt-key-encryption-password`), which must be the same one, and it does not start without it. A key saved in plain text by an older version is still read as it is.

Security properties: `gateway.security.default-auth-mode` (`NONE` or `API_KEY`; mode of routes with no `route_security` row, default `NONE`), `gateway.security.config-cache-seconds` (default 30) and `gateway.security.jwt-clock-skew-seconds` (tolerance for `exp`/`nbf`, default 30).

CIDR and header rules are cached like the other tables: `gateway.ip-range.cache-seconds` and `gateway.header-validation.cache-seconds` (both default 30, so a change can take that long to apply).

Management port: the actuator runs on its own port (`management.server.port=8081`) and exposes only `health`, `info` and `gateway` (`POST /actuator/gateway/refresh` reloads the routes from the database; [sbj-admin-gateway](../sbj-admin-gateway) calls it after every route change). Port 8081 is **not published** by the compose file, so it is only reachable inside the Docker network; never expose it to the internet. The administration of every table of this gateway (CRUD) lives in `sbj-admin-gateway`.

Optional property: `gateway.ip-filter.trust-forwarded-header=true` makes the gateway use the last value of `X-Forwarded-For` as the client IP. Enable it only behind a proxy that overwrites that header.

## Swagger documentation

Not applicable: the gateway does not expose its own REST endpoints. When a service is added, it must be documented with Swagger/OpenAPI.

## Architecture

- `GatewayFilter` (global filter, highest precedence) resolves the client IP through `ClientIpResolver` and applies the rules below, in order.
- IP rules (CIDR filtering): `GatewayFilter` asks `IpRangeService` whether the client IP may consume the matched route, using the `ip_range_rule` table. Ranges are CIDR notation (IPv4 and IPv6; a plain IP is a one-address range), can be global or per route, and can **deny** or **allow**: a deny always wins, and when allow rules apply the IP must be inside one of them. Only IP literals are ever parsed (a host name is never resolved, because with `trust-forwarded-header` the text comes from a client header). If rules apply and the IP is missing or malformed the request is rejected with `403`; if the rules cannot be loaded, with `503` (fail closed).
- Rate limiting: after the IP check, `GatewayFilter` asks `RateLimiterService` for a token of the bucket identified by **route + client IP**, so one noisy client does not affect other projects. The token bucket runs in Redis (the Lua script `src/main/resources/scripts/request_rate_limiter.lua`), so the counters are shared by every gateway instance. The limit of each route comes from the `rate_limit` table (read-only here, managed by admin-gateway). Exceeding it returns `429` with the `X-RateLimit-*` headers. If Redis fails the request is allowed (fail open).
- Header validation: after the rate limit, `HeaderValidationService` checks the mandatory headers of the matched route plus the global ones (`required_header` table). A header must be present and not blank and, if the rule has a `value_pattern`, the whole value must match that regular expression (values longer than 1024 characters never match, to bound regex cost). Failures return `400` naming the header; if the rules cannot be loaded the request is rejected with `503`. A rule whose regex is invalid is still enforced as "must be present".
- Quotas (`rate_limit.daily_quota` / `monthly_quota`, `V7__quotas.sql`): after the authentication, each API key or JWT subject can be capped to a number of requests per **UTC day** and per **UTC month** on the route (the rate limit smooths the traffic; a quota caps the total). `RedisQuotaServiceImpl` checks and consumes both counters atomically in one Lua script (`scripts/quota.lua`); a rejected request consumes nothing. Every response reports `X-Quota-Daily-Remaining` and `X-Quota-Monthly-Remaining`; when a quota is used up the answer is `429` with `Retry-After` (seconds until the next UTC day or month). Only authenticated requests have an identity, so a route with authentication `NONE` has no quota; fail open if Redis fails. The counters live in Redis (a Redis restart without persistence resets them).
- Changes applied at once: the rules the gateway caches for 30 seconds (IP rules, rate limits, route security, required headers) are dropped when the routes are refreshed. `ConfigRefreshListener` listens to `RefreshRoutesEvent` and calls `refresh()` on every `CacheRefreshable` service (`RefreshableCache` empties its snapshot, the next request loads it again), and sbj-admin-gateway asks for that refresh (`POST :8081/actuator/gateway/refresh`) after every change it commits. If the refresh cannot be requested, the caches still expire by themselves after `*.cache-seconds`. API keys are never cached.
- Endpoints of a route (`route.prefix` + table `route_endpoint`, `V8__route_endpoints.sql`): a route is a service (target, prefix, timeout, retries, circuit breaker, rate limit, security, CORS...) and has endpoints: each one a path (relative to the prefix) with its own methods and an enabled switch. Anything not listed answers 404. `PathRouteLocatorImpl` builds one Gateway route per enabled endpoint (path `prefix + endpoint.path`, its methods), **all with the name of the route**, so every rule keyed by the name (rate limit, API keys, security, quotas, CORS...) applies to all of them and they count as one in the logs and metrics. A route without endpoints keeps using its own `path` and `methods` (the older way); if the endpoints cannot be loaded the routes are not rebuilt and the gateway keeps the ones it has (building them without their endpoints would expose the whole path).
- Target path prefix (`route.target_prefix`, schema change `gateway-010` of `sbj-gateway-db`): the opposite of `strip_prefix`. After the prefix is removed, the gateway adds this path in front of what it sends to the service: prefix `/jsonmock` + target prefix `/api` makes `/jsonmock/countries` reach the service as `/api/countries`.
- Own policy per endpoint (`route_endpoint.auth_mode`, `replenish_rate`, `burst_capacity`, `identity_*`, `daily_quota`, `monthly_quota`; `V9__endpoint_policies.sql`): an endpoint can set its own authentication mode, limit per IP, limit per caller and quotas; what it leaves empty uses the policy of its route and shares its counters. A part that is set gets counters of its own (Redis keys use `route/<endpointKey>`, a short hash of the path and methods of the endpoint, so editing the route does not reset them): the busy endpoint of a service can have a bigger limit, or a small one, without using up the limit of the others. The mode of an endpoint replaces only the mode: the key and algorithm of the JWTs, and the API keys, are those of the route. The locator puts the policy in the route metadata `endpoint-policy` and `GatewayFilter` reads it, so there is no extra query per request.
- Several paths per route (the older way, a comma separated `path`): the `path` of a route may list several Ant patterns separated by commas (`/placeholder/posts/**,/placeholder/comments/**`), so a route exposes only those paths of a service and anything else answers 404 (a single `/prefix/**` would expose everything the service offers). `RouteOptionsUtils.parsePaths` splits them. Spring Cloud Gateway registers the CORS policy of a route under its first pattern only, so `PathRouteLocatorImpl` adds the other patterns to the global CORS configurations (and removes them on the next build).
- CORS (table `cors_rule`, `V6__cors_rule.sql`): which web pages may call a route from a browser. The rule of a route replaces the rule for every route (`route_name` NULL); a route with neither is not changed. `PathRouteLocatorImpl` puts the policy in the `cors` metadata of each route, which is what Spring Cloud Gateway turns into the answer to the preflight requests (`200` with the `Access-Control-*` headers, or `403` when the origin, method or headers are not allowed) and into the CORS headers of the other requests (a request from a not allowed origin is rejected with `403`); the headers of the target are replaced (`DedupeResponseHeader`). The admin API asks the gateway to reload its routes after every change, so it is applied right away. Notes: Spring answers the preflight requests **before the gateway filter**, so the IP rules, rate limit and authentication do not apply to them; a route without a CORS rule answers its preflight requests with an empty `200` (the target never sees them); credentials are never allowed together with the `*` origin. Routes restricted to some methods also match `OPTIONS` (so the preflight finds the route); any other `OPTIONS` request on them answers `404`.
- Observability (`GatewayObservabilityService`, called by `GatewayFilter`): every request gets a correlation id (`X-Correlation-Id`: the client's when it matches `[A-Za-z0-9._-]{1,64}`, otherwise a UUID) that is returned in the response and sent to the target service; one access log line per request goes to the logger `gateway.access` (method, path without query string, route, status, duration, IP, identity, correlation id); and Micrometer metrics are exposed in Prometheus format at `http://<host>:8081/actuator/prometheus` (management port, not published by the compose file): `gateway_http_requests_seconds` (tags route, method, status) and `gateway_rejections_total` (tags route, reason = IP_RULES, RATE_LIMIT, HEADERS, AUTHENTICATION, IDENTITY_RATE_LIMIT). Requests that match no route never reach the filter, so they are not logged or counted.
- Identity rate limit: after the authentication, if the route has `identity_replenish_rate`/`identity_burst_capacity` in `rate_limit`, each authenticated caller (API key, or JWT subject = OAuth client id) gets its own bucket (`IdentityUtils` builds the identity; it never contains the credential), so clients behind the same IP (NAT, proxy) do not share a limit. Exceeded: 429; Redis failures fail open. Databases created before need `scripts/migrations/V3__rate_limit_identity.sql`.
- Authentication: after the header validation, `GatewayFilter` asks `AuthenticationService` to authenticate the request according to the mode of the matched route (`route_security` table): `NONE`, `API_KEY` (header `X-API-Key`), `JWT` (header `Authorization: Bearer <token>`) or `API_KEY_OR_JWT` (the API key is used when its header is present, otherwise the JWT). API keys are stored hashed (SHA-256) and bound to a route, so a key of one project is useless on another; they can expire and are checked against the database on every request, so revoking one is immediate. JWTs are verified with the algorithm and key (HS256 secret or RS256 public key) configured **per route**, so every project can sign with its own key; the token header algorithm must match the route one (prevents `alg=none` and algorithm confusion), the signature must be valid and the `exp` claim is mandatory and checked (`nbf` too when present). Failures return `401`; if the configuration or the credentials cannot be checked the request is rejected with `503` (fail closed). Authentication also runs when the client IP cannot be resolved. If a JWT carries a `routes` claim (the tokens issued by [sbj-gateway-security](../sbj-gateway-security) do), the route being called must be in it; otherwise the request is rejected with `401`. Tokens without that claim (any other issuer) are not affected.
- `GlobalExceptionHandler` (a `WebExceptionHandler`, because `@RestControllerAdvice` does not catch exceptions raised in gateway filters) converts `ServicioException` (message + HTTP status), `ResponseStatusException` and any other error into a JSON `ErrorResponseDto`. Unexpected errors return a generic message.
- `PathRouteLocatorImpl` builds the routes from the `route` table; `GatewayRouteService.refreshRoutes()` reloads them. Each route has options (interpreted by `RouteOptionsUtils`): `enabled` (a disabled route is not loaded: 404), `methods` (comma separated; other methods do not match the route: 404), `strip_prefix` (leading path segments removed before forwarding) and `response_timeout_ms` (route metadata `response-timeout`). Databases created before these columns existed need `scripts/migrations/V2__route_options.sql`.
  Resilience options per route (`V5__route_resilience.sql`): `retries` (0-5) retries a failed **GET, HEAD or OPTIONS** (502, 503, 504 or a connection error, with a short exponential backoff; other methods are never retried, so a payment is not charged twice) and `circuit_breaker_enabled` protects the target with a Resilience4j circuit breaker (named after the route): 500, 502, 503, 504 and timeouts count as failures, and once `gateway.resilience.failure-rate-threshold` (50 %) of the last `sliding-window-size` (20) calls fail, with at least `minimum-calls` (10), the gateway answers `503` at once for `wait-seconds-in-open` (30 s) and then tries again. The circuit wraps the retries (a retried request counts as one call) and its time limit is `timeout-seconds` (300), so the real timeout of a route is its `response_timeout_ms`.

## Diagrams

### Class diagram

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
    GatewayFilter ..> ServicioException : throws
    ClientIpResolverImpl ..|> ClientIpResolver
    GlobalExceptionHandler ..> ServicioException : handles
    GlobalExceptionHandler ..> ErrorResponseDto : writes
```

### Sequence diagram

```mermaid
sequenceDiagram
    participant C as Client
    participant F as GatewayFilter
    participant D as MySQL
    participant R as Redis
    participant H as GlobalExceptionHandler
    participant T as Target service
    C->>F: Request
    F->>D: IP rules (CIDR allow/deny)
    D-->>F: allowed / denied
    alt denied
        F-->>H: ServicioException(403)
        H-->>C: 403 JSON error
    else allowed
        F->>R: consume token (route + ip)
        R-->>F: allowed / exceeded (429)
        F->>D: required headers (400 if missing)
        F->>D: read route security / API key
        D-->>F: credentials valid? (401 if not)
        F->>T: Route request
        T-->>C: Response
    end
```

## Author

Java Universe
