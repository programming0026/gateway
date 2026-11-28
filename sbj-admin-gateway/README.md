# sbj-admin-gateway

🌐 **Language: English** | [Español](README.es.md)

## Introduction

`sbj-admin-gateway` is the administration API of [sbj-gateway](../sbj-gateway). It owns the CRUD of the tables that the gateway reads, so the gateway behaviour (routes, IP rules, rate limits, authentication, API keys and mandatory headers) can be changed without redeploying it:

| Resource | Path | Table |
|---|---|---|
| Quotas: part of the rate limit (`dailyQuota`, `monthlyQuota`) | `/api/admin/gateway/rate-limits` | `rate_limit` |
| CORS rules | `/api/admin/gateway/cors-rules` | `cors_rule` |
| Audit log (read only) | `/api/admin/gateway/audit-logs` | `audit_log` |
| Routes (several comma separated paths, enabled, allowed methods, path segments to strip, response timeout, retries, circuit breaker) | `/api/admin/gateway/routes` | `route` |
| IP range rules (CIDR allow/deny) | `/api/admin/gateway/ip-range-rules` | `ip_range_rule` |
| Rate limits | `/api/admin/gateway/rate-limits` | `rate_limit` |
| Route security (none / API key / JWT) | `/api/admin/gateway/route-securities` | `route_security` |
| API keys | `/api/admin/gateway/api-keys` | `api_key` |
| Required headers | `/api/admin/gateway/required-headers` | `required_header` |

Every resource supports `GET` (paged list, optional `routeName` filter), `GET /{id}`, `POST`, `PUT /{id}` and `DELETE /{id}`.

> **Breaking change:** the old route endpoints (`/route/create`, `/route/update/{id}`, `/route/delete/{id}`) were replaced by the REST style above.

## Requirements

- Java 21
- Maven 3.9+
- The MySQL database `gateway-db` with the tables of sbj-gateway (`sbj-gateway-db` (Liquibase)). This project does **not** create or alter tables (`ddl-auto=none`).
- A running sbj-gateway if you want route changes to be applied immediately (optional).

## Installation

Configuration (environment variables):

| Variable | Default | Meaning |
|---|---|---|
| `ADMIN_PASSWORD` | none | Password of the **first** administrator, created when there are no users. Once there are users it is ignored (see *Users of the console*). Without users and without it the application does not start |
| `ADMIN_USER` | `admin` | User name of the first administrator |
| `MYSQL_SERVER` / `MYSQL_PORT` | `localhost` / `3306` | Database host and port |
| `MYSQL_USER` / `MYSQL_ROOT_PASSWORD` | `root` / empty | Database credentials |
| `GATEWAY_REFRESH_URL` | empty (disabled) | Gateway endpoint that reloads its routes, e.g. `http://sbj-gateway:8081/actuator/gateway/refresh` |
| `ADMIN_CORS_ORIGINS` | empty (CORS disabled) | Comma separated list of allowed origins |

```bash
export ADMIN_PASSWORD='change-me'
mvn clean verify
mvn spring-boot:run          # http://localhost:9090
```

### Docker

Start the sbj-gateway stack first (it creates the `sbj-gateway_default` network and the database), then:

```bash
docker compose up --build -d
```

The compose file has no passwords of its own: it reads `ADMIN_USER`, `ADMIN_PASSWORD` and `MYSQL_ROOT_PASSWORD` from the `.env` of the root folder (copy `../.env.example`). By hand: `docker compose --env-file ../.env up --build -d`.

### Quick example

```bash
# create a route (the gateway reloads its routes right after)
curl -u admin:<ADMIN_PASSWORD> -H "Content-Type: application/json" \
  -d '{"name":"project-a","path":"/project-a/**","uri":"http://project-a:8080"}' \
  http://localhost:9090/api/admin/gateway/routes

# generate an API key for it (the key value is shown ONLY in this response)
curl -u admin:<ADMIN_PASSWORD> -H "Content-Type: application/json" \
  -d '{"routeName":"project-a"}' http://localhost:9090/api/admin/gateway/api-keys

# require that route to use API keys
curl -u admin:<ADMIN_PASSWORD> -H "Content-Type: application/json" \
  -d '{"routeName":"project-a","authMode":"API_KEY"}' http://localhost:9090/api/admin/gateway/route-securities
```

## Swagger documentation

- Swagger UI: `http://localhost:9090/swagger-ui.html`
- OpenAPI document: `http://localhost:9090/v3/api-docs`

The documentation is public; to call the endpoints from Swagger UI press **Authorize** and enter the administrator credentials (HTTP Basic).

## Architecture

- **Security:** Spring Security with HTTP Basic and the users of the database (`admin_user`, BCrypt, roles `ADMIN` and `USER`, stateless; see *Users of the console*). Only the health check, `info` and the API documentation are public. The actuator exposes only `health` and `info`.
- **Layers:** `controller` (REST + Swagger) → `service` (rules and transactions) → `repository` (Spring Data JPA) → `model` (entities). Requests and responses are records in `dto`; there is no entity in the API.
- **Consistency:** the rules refer to a route by its `name`. `RouteReferenceService` checks that the route exists when a rule is created and prevents renaming or deleting a route that other rules still refer to (`409`). A route can only have one rate limit and one security configuration (`409`).
- **API keys:** the server generates the key (`sbj_` + 256 random bits), stores only its SHA-256 hash (the same hash sbj-gateway computes from the `X-API-Key` header) and returns the value **once**, in the response of the creation. Keys can be deactivated, given an expiration or deleted. Neither the key nor its hash is ever returned afterwards.
- **JWT keys are stored encrypted** (AES-256-GCM, format `enc:v1:` + Base64) with the password `JWT_KEY_ENCRYPTION_PASSWORD`, which is not in the database: whoever can read `route_security` cannot read the keys. They are encrypted, not hashed, because the gateway needs the original HS256 secret to check every signature. The application does not start without that password, and keys saved in plain text by an older version are encrypted when it starts.
- **JWT keys:** validated with the rules the gateway uses (HS256: at least 32 characters; RS256: a PEM RSA public key of at least 2048 bits). They are write only (responses only say `jwtKeyConfigured`); on update the stored key is kept when none is sent and the algorithm does not change. Modes that do not use JWT clear the key.
- **Endpoints of a route:** `RouteRequestDto` accepts `prefix` and `endpoints` (each with a `path` relative to the prefix, `methods` and `enabled`). The route path is rebuilt from them (`prefix + path`, comma separated, at most 255 characters), the segments to strip default to those of the prefix, and replacing a route replaces all its endpoints (renaming moves them, deleting removes them). Sending `path` without endpoints keeps the older way. `LegacyRouteMigrationRunner` converts the routes that have only a path to a prefix and endpoints when the application starts (only when the rebuilt path is exactly the old one, and only once; `ADMIN_MIGRATE_LEGACY_ROUTES=false` disables it).
- **Target path prefix** (`targetPrefix`, optional, e.g. `/api`): the gateway adds it in front of the path it sends to the service, after removing the prefix. With the prefix `/jsonmock` and the target prefix `/api`, `/jsonmock/countries` reaches the service as `/api/countries`.
- **Own policy per endpoint:** each endpoint of `endpoints` can also carry `authMode` (e.g. `NONE` for a public endpoint of a route that needs the API key) and `limits` (`replenishRate`/`burstCapacity` per IP, `identityReplenishRate`/`identityBurstCapacity` per API key or JWT subject, `dailyQuota`, `monthlyQuota`). A rate and its burst must be sent together; empty = the policy of the route. Saved with the endpoints (replacing a route replaces them), read by the gateway from the route metadata on the next reload, which the admin asks for right away.
- **OpenAPI import** (`/api/admin/gateway/openapi-previews` and `/openapi-imports`): creates routes from an OpenAPI 3.x / Swagger 2.0 document (JSON or YAML) sent as text or downloaded from a URL. The preview shows what would be created and changes nothing; the import creates the routes that do not exist yet, with the API key security and the required headers the document asks for, all or nothing and with one gateway reload. Three modes: `ENDPOINTS` (recommended: **one route** whose endpoints are the operations of the document, so only what it declares is exposed, with one rate limit, security and CORS; the operations of a path share an endpoint, and an operation that needs security the gateway cannot infer gets its own endpoint, created **disabled**, while the rest of the route stays secured; when the route asks for the API key, the operations the document leaves public get a **public endpoint of their own** (own authentication `NONE`), so they stay public), `PER_API` (one wildcard route `/prefix<basePath>/**` that exposes everything the service offers) or `PER_OPERATION` (one route per method and path, each with its own security and limits). The public path is `routePrefix + base path of the server + path`; the prefix is removed before calling the service (`stripPrefix`), so the service receives what the document describes. Safety: a route that needs security the document cannot give (a JWT key, basic authentication) is created **disabled**, never open; an existing route with the same path and methods is skipped (the import is repeatable) and a wildcard route that overlaps the new one is reported; at most 200 routes. URLs: only http/https, never redirected, 5 MB and 20 s at most, and loopback/private addresses are refused unless `ADMIN_OPENAPI_ALLOW_PRIVATE_HOSTS=true` (the docker-compose default for development; link-local addresses such as the cloud metadata service are never allowed). A header sent in another place than `X-API-Key` is reported: the gateway only reads that one.
- **Gateway refresh:** when a route is created, updated or deleted, `RouteService` publishes a `RouteChangedEvent`; `GatewayRefreshListener` handles it **after the commit** and posts to `GATEWAY_REFRESH_URL` so the gateway reloads its routes. If the gateway cannot be reached the change stays saved and only a warning is logged. The IP rules, rate limits, route security and required headers ask for the same refresh through `ConfigRefreshInterceptor` (the gateway drops its cached rules on it); the CORS rules go through `RouteChangedEvent` too. If the refresh cannot be requested the gateway still sees the change when its short cache expires (30 seconds by default). API keys are checked on every request and need no refresh.
- **Errors:** `GlobalExceptionHandler` turns everything into an `ErrorResponseDto` (`ServicioException` keeps its status; validation errors list the fields; constraint violations answer `409`; unexpected errors answer a generic `500` without details).
- **Dates:** every date and time is UTC (the gateway compares API key expirations against the UTC clock).

## Diagrams

### Class diagram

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
    RouteServiceImpl ..> RouteChangedEvent : publishes
    IpRangeRuleService ..> RouteReferenceService
    RateLimitService ..> RouteReferenceService
    RouteSecurityService ..> RouteReferenceService
    ApiKeyService ..> RouteReferenceService
    RequiredHeaderService ..> RouteReferenceService
    RouteReferenceServiceImpl ..|> RouteReferenceService
    GatewayRefreshListener ..> RouteChangedEvent : handles after commit
    GatewayRefreshListener --> GatewayRefreshClient
    RestClientGatewayRefreshClient ..|> GatewayRefreshClient
    GlobalExceptionHandler ..> ServicioException : handles
    GlobalExceptionHandler ..> ErrorResponseDto : writes
    RouteSecurityService ..> AuthMode
    RouteSecurityService ..> JwtAlgorithm
    IpRangeRuleService ..> IpRuleType
```

### Sequence diagram: creating a route

```mermaid
sequenceDiagram
    participant A as Administrator
    participant C as RouteController
    participant S as RouteServiceImpl
    participant D as MySQL
    participant L as GatewayRefreshListener
    participant G as sbj-gateway
    A->>C: POST /api/admin/gateway/routes (HTTP Basic)
    C->>S: create(request)
    S->>D: name already used?
    S->>D: insert route (transaction)
    D-->>S: commit
    S-->>C: RouteDto
    C-->>A: 201 Created + Location
    S-)L: RouteChangedEvent (after commit)
    L->>G: POST /actuator/gateway/refresh
    G->>D: reload the routes
```

## Author

Java Universe

## Users of the console

The users are stored in the table `admin_user` (created by `sbj-gateway-db`), with a BCrypt hash and a role:

| Role | Can do |
|------|--------|
| `ADMIN` | everything, including creating, editing and deleting users (`/api/admin/gateway/users`) |
| `USER` | manage the gateway (routes, rules, keys...) but **not** the users (403) |

- **First administrator:** when the table is empty at start-up it is created from `ADMIN_USER` / `ADMIN_PASSWORD`. After that those variables are ignored: the passwords live in the database and are changed from the console.
- **Change the own password:** `POST /api/admin/gateway/users/change-password` is public (the sign in page uses it): it needs the user, the **current** password and the new one (8-72 characters, different from the current one). A wrong user, a wrong password and a deactivated user answer the same `401`, so it cannot be used to find out which users exist. **Failed attempts are limited:** 3 wrong passwords in a row for a user name (counted for the HTTP Basic sign in and for this endpoint together; user names that do not exist count too) lock it for 15 minutes, even for the right password: `429` with `Retry-After`. A right password clears the count. Settings: `ADMIN_MAX_FAILED_ATTEMPTS` (3) and `ADMIN_LOCKOUT_MINUTES` (15). The counters are in memory (lost on restart) and per server, so the security server has its own (`SECURITY_MAX_FAILED_ATTEMPTS`, `SECURITY_LOCKOUT_MINUTES`).
- **Rules:** a sign in name is unique (any case) and cannot be changed; nobody can delete or deactivate themselves; the last active administrator cannot be deleted, demoted or deactivated (409). A deactivated user cannot sign in.
- `GET /api/admin/gateway/users/me` tells any signed in user their name and role (the console uses it to decide what to show).
- `sbj-gateway-security` reads the same table, so a user signs in to the OAuth clients and API keys pages with the same credentials.
