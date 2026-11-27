# sbj-gateway-security

🌐 **Language: English** | [Español](README.es.md)

## Introduction

`sbj-gateway-security` is the authorization server of [sbj-gateway](../sbj-gateway). It issues the credentials the gateway validates:

- **JWT access tokens** (OAuth2 `client_credentials` grant, signed with **RS256**) through Spring Security's authorization server (`POST /oauth2/token`, JWK Set at `GET /oauth2/jwks`).
- **API keys**, which an authenticated client generates for the routes it is allowed to use. Only the SHA-256 hash is stored, in the `api_key` table that the gateway reads, so a new key works on the gateway immediately.

The administrator registers the OAuth2 clients and decides which gateway routes each one may use. Built with **Spring Boot 4.2**, **Spring Security 7 (OAuth2 Authorization Server)**, **Java 21** and **Maven**.

## Requirements

- Java 21 and Maven 3.9+
- The MySQL database `gateway-db` with the tables of sbj-gateway (`sbj-gateway-db` (Liquibase)). The `security_*` tables are created by `sbj-gateway-db` too: this project never creates tables (`ddl-auto=none`), so run Liquibase first (`start-all` does it).
- Docker (optional)

## Installation

Configuration (environment variables):

| Variable | Default | Meaning |
|---|---|---|
| `SIGNING_KEY_PASSWORD` | **none (required)** | Encrypts the private signing key stored in the database. Do not change it after the first start: the key could not be read any more |
| `SECURITY_ISSUER` | `http://localhost:9091` | Public URL of this server: the `iss` claim of the tokens |
| `MYSQL_SERVER` / `MYSQL_PORT` | `localhost` / `3306` | Database host and port |
| `MYSQL_USER` / `MYSQL_ROOT_PASSWORD` | `root` / empty | Database credentials |
| `SECURITY_API_KEYS_MAX_PER_CLIENT` | `50` | Maximum number of API keys of a client |

```bash
export SIGNING_KEY_PASSWORD='change-me'
mvn clean verify
mvn spring-boot:run          # http://localhost:9091
```

### Docker

Start the sbj-gateway stack first (it creates the `sbj-gateway_default` network and the database), then:

```bash
docker compose up --build -d
```

The compose file has no passwords of its own: it reads `SIGNING_KEY_PASSWORD` and `MYSQL_ROOT_PASSWORD` from the `.env` of the root folder (copy `../.env.example`). By hand: `docker compose --env-file ../.env up --build -d`.

### Using it with the gateway

```bash
# 1. The public key that verifies the tokens
curl -s http://localhost:9091/api/security/public-key.pem

# 2. Make a route trust this server: store that key as its RS256 key (sbj-admin-gateway)
jq -n --arg key "$(curl -s http://localhost:9091/api/security/public-key.pem)" \
  '{routeName:"payments-microservices", authMode:"API_KEY_OR_JWT", jwtAlgorithm:"RS256", jwtKey:$key}' |
  curl -u admin:<ADMIN_PASSWORD> -H 'Content-Type: application/json' -d @- \
    http://localhost:9090/api/admin/gateway/route-securities

# 3. Register a client for that route (the secret is shown only in this response)
curl -u admin:<ADMIN_PASSWORD> -H 'Content-Type: application/json' \
  -d '{"clientId":"billing","clientName":"Billing","routes":["payments-microservices"]}' \
  http://localhost:9091/api/security/clients

# 4. The client asks for an access token
curl -u billing:<client-secret> -d grant_type=client_credentials http://localhost:9091/oauth2/token

# 5. ...and calls the gateway with it
curl -H "Authorization: Bearer <access_token>" http://localhost:8080/payments/...

# 6. Or the client generates an API key for the route (shown only once) and uses it
curl -H "Authorization: Bearer <access_token>" -H 'Content-Type: application/json' \
  -d '{"routeName":"payments-microservices"}' http://localhost:9091/api/security/api-keys
curl -H "X-API-Key: <api-key>" http://localhost:8080/payments/...
```

## Swagger documentation

- Swagger UI: `http://localhost:9091/swagger-ui.html`
- OpenAPI document: `http://localhost:9091/v3/api-docs`

The documentation is public. To try the endpoints press **Authorize**: *basicAuth* for the client management (administrator) and *bearerAuth* with an access token for the API keys. The OAuth2 endpoints (`/oauth2/token`, `/oauth2/jwks`, `/.well-known/oauth-authorization-server`) belong to Spring's authorization server and are not in that document.

## Architecture

- **Two security filter chains.** The first one only matches the authorization server endpoints (`/oauth2/**`, `/.well-known/**`) and authenticates the clients with their id and secret (HTTP Basic or form). The second one protects the REST API: `/api/security/clients` requires the administrator (HTTP Basic), `/api/security/api-keys` requires a valid access token issued by this server (Bearer, role `CLIENT`), the public key, the health check and Swagger are public and anything else is denied. Neither answers with a `WWW-Authenticate: Basic` challenge (it makes browsers open their own login dialog).
- **Clients** are stored in `security_client` (secret as a bcrypt hash) with the routes they may use in `security_client_route`. `JpaRegisteredClientRepository` exposes only the **active** ones to the authorization server, always with the `client_credentials` grant and self-contained JWT tokens, so deactivating a client stops its token requests at once.
- **Per-route authorization.** Every access token carries a `routes` claim with the names of the routes of the client. sbj-gateway rejects (`401`) a token whose `routes` does not include the route being called, so a token for one route cannot be used on another route that trusts the same key. A client without routes gets no token (without the claim the token would be accepted everywhere).
- **Signing key.** An RSA 2048 key pair is generated the first time and stored in `security_signing_key`; the private key is encrypted with AES-256 using `SIGNING_KEY_PASSWORD`. It is stable across restarts and instances. The public key is published as JWK Set (`/oauth2/jwks`) and as PEM (`/api/security/public-key.pem`), the format the gateway stores in `route_security`.
- **API keys.** `ClientApiKeyServiceImpl` generates `sbj_` + 256 random bits, stores only the SHA-256 hash in `api_key` (the same hash the gateway computes from `X-API-Key`) and records the owner in `security_client_api_key`. Authorization is checked against the database, not against the token claims: a client that was deactivated or that lost a route cannot create keys with a token that is still valid. Deactivating a client, or taking a route away from it, deactivates the affected keys; deleting a client deletes its keys. Each client can have a limited number of keys. The administrator can list the keys of any client (`GET /api/security/clients/{clientId}/api-keys`, without their values) and revoke them (`DELETE /api/security/clients/{clientId}/api-keys/{id}`); the web console (`angular-gateway`) uses these endpoints.
- **Errors.** `GlobalExceptionHandler` answers every failure with an `ErrorResponseDto` (`ServicioException` keeps its status; validation errors list the fields; unexpected errors answer a generic `500`).
- **Limits.** The tokens are self-contained JWTs: they cannot be revoked before they expire (use a short lifetime, 60 s to 24 h, default 1 h), and rotating the signing key means updating the public key of every route. There is no rate limit on `/oauth2/token`.

## Diagrams

### Class diagram

```mermaid
classDiagram
    class AuthorizationServerConfig
    class ApiSecurityConfig
    class JpaRegisteredClientRepository
    class RoutesClaimTokenCustomizer
    class SigningKeyService {
        <<interface>>
    }
    class SigningKeyServiceImpl
    class ClientController
    class ApiKeyController
    class PublicKeyController
    class ClientService {
        <<interface>>
    }
    class ClientServiceImpl
    class ClientApiKeyService {
        <<interface>>
    }
    class ClientApiKeyServiceImpl
    class RouteReferenceService {
        <<interface>>
    }
    class ClientApplication
    class SigningKey
    class ApiKey
    class ClientApiKey
    class Route
    class GlobalExceptionHandler
    class ServicioException
    AuthorizationServerConfig --> SigningKeyService : JWK source
    AuthorizationServerConfig --> JpaRegisteredClientRepository : clients
    AuthorizationServerConfig --> RoutesClaimTokenCustomizer : routes claim
    SigningKeyServiceImpl ..|> SigningKeyService
    SigningKeyServiceImpl ..> SigningKey
    JpaRegisteredClientRepository ..> ClientApplication
    RoutesClaimTokenCustomizer ..> ClientApplication
    ClientController --> ClientService
    ApiKeyController --> ClientApiKeyService
    PublicKeyController --> SigningKeyService
    ClientServiceImpl ..|> ClientService
    ClientServiceImpl --> RouteReferenceService
    ClientServiceImpl ..> ClientApplication
    ClientServiceImpl ..> ApiKey : deactivates / deletes
    ClientApiKeyServiceImpl ..|> ClientApiKeyService
    ClientApiKeyServiceImpl --> RouteReferenceService
    ClientApiKeyServiceImpl ..> ApiKey : writes (table read by the gateway)
    ClientApiKeyServiceImpl ..> ClientApiKey
    RouteReferenceService ..> Route : reads
    ApiSecurityConfig ..> ClientController : administrator
    ApiSecurityConfig ..> ApiKeyController : access token
    GlobalExceptionHandler ..> ServicioException : handles
```

### Sequence diagram: token and API key

```mermaid
sequenceDiagram
    participant C as Client application
    participant S as sbj-gateway-security
    participant D as MySQL
    participant G as sbj-gateway
    C->>S: POST /oauth2/token (client_id + secret, client_credentials)
    S->>D: active client and its routes
    S-->>C: JWT (RS256, claim routes)
    C->>G: request with Authorization: Bearer JWT
    G->>G: verifies signature, exp and that routes includes the route
    G-->>C: response
    C->>S: POST /api/security/api-keys (Bearer JWT)
    S->>D: client active and route allowed?
    S->>D: insert api_key (SHA-256 hash only)
    S-->>C: 201 + API key (only time)
    C->>G: request with X-API-Key
    G->>D: looks up the hash for the route
    G-->>C: response
```

## Author

Java Universe
