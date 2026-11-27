# sbj-gateway-security

🌐 **Idioma: Español** | [English](README.md)

## Introducción

`sbj-gateway-security` es el servidor de autorización de [sbj-gateway](../sbj-gateway). Emite las credenciales que el gateway valida:

- **Access tokens JWT** (grant `client_credentials` de OAuth2, firmados con **RS256**) mediante el servidor de autorización de Spring Security (`POST /oauth2/token`, JWK Set en `GET /oauth2/jwks`).
- **API keys**, que un cliente autenticado genera para las rutas que tiene permitidas. Solo se guarda el hash SHA-256, en la tabla `api_key` que lee el gateway, por lo que una key nueva funciona en el gateway de inmediato.

El administrador registra los clientes OAuth2 y decide qué rutas del gateway puede usar cada uno. Construido con **Spring Boot 4.2**, **Spring Security 7 (OAuth2 Authorization Server)**, **Java 21** y **Maven**.

## Requisitos

- Java 21 y Maven 3.9+
- La base de datos MySQL `gateway-db` con las tablas de sbj-gateway (`sbj-gateway-db`, con Liquibase). Las tablas `security_*` también las crea `sbj-gateway-db`: este proyecto nunca crea tablas (`ddl-auto=none`), así que ejecuta Liquibase primero (`start-all` lo hace).
- Docker (opcional)

## Instalación

Configuración (variables de entorno):

| Variable | Por defecto | Significado |
|---|---|---|
| `SIGNING_KEY_PASSWORD` | **ninguna (obligatoria)** | Cifra la llave privada de firma guardada en la base de datos. No la cambies después del primer arranque: la llave dejaría de poder leerse |
| `SECURITY_ISSUER` | `http://localhost:9091` | URL pública de este servidor: el claim `iss` de los tokens |
| `MYSQL_SERVER` / `MYSQL_PORT` | `localhost` / `3306` | Host y puerto de la base de datos |
| `MYSQL_USER` / `MYSQL_ROOT_PASSWORD` | `root` / vacío | Credenciales de la base de datos |
| `SECURITY_API_KEYS_MAX_PER_CLIENT` | `50` | Número máximo de API keys de un cliente |

```bash
export SIGNING_KEY_PASSWORD='cambiame'
mvn clean verify
mvn spring-boot:run          # http://localhost:9091
```

### Docker

Levanta primero el stack de sbj-gateway (crea la red `sbj-gateway_default` y la base de datos) y después:

```bash
docker compose up --build -d
```

El compose no trae contraseñas propias: lee `SIGNING_KEY_PASSWORD` y `MYSQL_ROOT_PASSWORD` del `.env` de la carpeta raíz (copia `../.env.example`). A mano: `docker compose --env-file ../.env up --build -d`.

### Uso con el gateway

```bash
# 1. La llave pública que verifica los tokens
curl -s http://localhost:9091/api/security/public-key.pem

# 2. Hacer que una ruta confíe en este servidor: guardar esa llave como su llave RS256 (sbj-admin-gateway)
jq -n --arg key "$(curl -s http://localhost:9091/api/security/public-key.pem)" \
  '{routeName:"payments-microservices", authMode:"API_KEY_OR_JWT", jwtAlgorithm:"RS256", jwtKey:$key}' |
  curl -u admin:<ADMIN_PASSWORD> -H 'Content-Type: application/json' -d @- \
    http://localhost:9090/api/admin/gateway/route-securities

# 3. Registrar un cliente para esa ruta (el secret se muestra solo en esta respuesta)
curl -u admin:<ADMIN_PASSWORD> -H 'Content-Type: application/json' \
  -d '{"clientId":"billing","clientName":"Billing","routes":["payments-microservices"]}' \
  http://localhost:9091/api/security/clients

# 4. El cliente pide un access token
curl -u billing:<client-secret> -d grant_type=client_credentials http://localhost:9091/oauth2/token

# 5. ...y llama al gateway con él
curl -H "Authorization: Bearer <access_token>" http://localhost:8080/payments/...

# 6. O el cliente genera una API key para la ruta (se muestra una sola vez) y la usa
curl -H "Authorization: Bearer <access_token>" -H 'Content-Type: application/json' \
  -d '{"routeName":"payments-microservices"}' http://localhost:9091/api/security/api-keys
curl -H "X-API-Key: <api-key>" http://localhost:8080/payments/...
```

## Documentación de Swagger

- Swagger UI: `http://localhost:9091/swagger-ui.html`
- Documento OpenAPI: `http://localhost:9091/v3/api-docs`

La documentación es pública. Para probar los endpoints presiona **Authorize**: *basicAuth* para la gestión de clientes (administrador) y *bearerAuth* con un access token para las API keys. Los endpoints OAuth2 (`/oauth2/token`, `/oauth2/jwks`, `/.well-known/oauth-authorization-server`) pertenecen al servidor de autorización de Spring y no aparecen en ese documento.

## Arquitectura

- **Dos filter chains de seguridad.** La primera solo atiende los endpoints del servidor de autorización (`/oauth2/**`, `/.well-known/**`) y autentica a los clientes con su id y secret (HTTP Basic o formulario). La segunda protege la API REST: `/api/security/clients` exige al administrador (HTTP Basic), `/api/security/api-keys` exige un access token válido emitido por este servidor (Bearer, rol `CLIENT`), la llave pública, el health check y Swagger son públicos y todo lo demás se deniega. Ninguna responde con el desafío `WWW-Authenticate: Basic` (hace que los navegadores abran su propio diálogo de login).
- **Clientes** guardados en `security_client` (secret como hash bcrypt) con las rutas que pueden usar en `security_client_route`. `JpaRegisteredClientRepository` expone al servidor de autorización solo los **activos**, siempre con el grant `client_credentials` y tokens JWT autocontenidos, por lo que desactivar un cliente detiene sus peticiones de token al instante.
- **Autorización por ruta.** Cada access token lleva un claim `routes` con los nombres de las rutas del cliente. sbj-gateway rechaza (`401`) un token cuyo `routes` no incluye la ruta que se está llamando, así que un token de una ruta no sirve en otra ruta que confíe en la misma llave. Un cliente sin rutas no recibe token (sin el claim, el token sería aceptado en todas partes).
- **Llave de firma.** Un par RSA 2048 se genera la primera vez y se guarda en `security_signing_key`; la llave privada se cifra con AES-256 usando `SIGNING_KEY_PASSWORD`. Es estable entre reinicios e instancias. La llave pública se publica como JWK Set (`/oauth2/jwks`) y como PEM (`/api/security/public-key.pem`), el formato que el gateway guarda en `route_security`.
- **API keys.** `ClientApiKeyServiceImpl` genera `sbj_` + 256 bits aleatorios, guarda solo el hash SHA-256 en `api_key` (el mismo que calcula el gateway a partir de `X-API-Key`) y registra al dueño en `security_client_api_key`. La autorización se comprueba contra la base de datos, no contra los claims del token: un cliente desactivado, o que perdió una ruta, no puede crear keys con un token todavía vigente. Desactivar un cliente, o quitarle una ruta, desactiva las keys afectadas; borrar un cliente borra sus keys. Cada cliente puede tener un número limitado de keys. El administrador puede listar las keys de cualquier cliente (`GET /api/security/clients/{clientId}/api-keys`, sin sus valores) y revocarlas (`DELETE /api/security/clients/{clientId}/api-keys/{id}`); la consola web (`angular-gateway`) usa estos endpoints.
- **Errores.** `GlobalExceptionHandler` responde cada falla con un `ErrorResponseDto` (`ServicioException` conserva su estado; los errores de validación listan los campos; los inesperados responden un `500` genérico).
- **Límites.** Los tokens son JWT autocontenidos: no se pueden revocar antes de que expiren (usa una vida corta, de 60 s a 24 h, por defecto 1 h), y rotar la llave de firma implica actualizar la llave pública de cada ruta. No hay rate limit en `/oauth2/token`.

## Diagramas

### Diagrama de clases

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
    AuthorizationServerConfig --> SigningKeyService : fuente JWK
    AuthorizationServerConfig --> JpaRegisteredClientRepository : clientes
    AuthorizationServerConfig --> RoutesClaimTokenCustomizer : claim routes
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
    ClientServiceImpl ..> ApiKey : desactiva / borra
    ClientApiKeyServiceImpl ..|> ClientApiKeyService
    ClientApiKeyServiceImpl --> RouteReferenceService
    ClientApiKeyServiceImpl ..> ApiKey : escribe (tabla que lee el gateway)
    ClientApiKeyServiceImpl ..> ClientApiKey
    RouteReferenceService ..> Route : lee
    ApiSecurityConfig ..> ClientController : administrador
    ApiSecurityConfig ..> ApiKeyController : access token
    GlobalExceptionHandler ..> ServicioException : maneja
```

### Diagrama de secuencia: token y API key

```mermaid
sequenceDiagram
    participant C as Aplicación cliente
    participant S as sbj-gateway-security
    participant D as MySQL
    participant G as sbj-gateway
    C->>S: POST /oauth2/token (client_id + secret, client_credentials)
    S->>D: cliente activo y sus rutas
    S-->>C: JWT (RS256, claim routes)
    C->>G: petición con Authorization: Bearer JWT
    G->>G: verifica firma, exp y que routes incluya la ruta
    G-->>C: respuesta
    C->>S: POST /api/security/api-keys (Bearer JWT)
    S->>D: ¿cliente activo y ruta permitida?
    S->>D: inserta api_key (solo el hash SHA-256)
    S-->>C: 201 + API key (única vez)
    C->>G: petición con X-API-Key
    G->>D: busca el hash para la ruta
    G-->>C: respuesta
```

## Autor

Java Universe
