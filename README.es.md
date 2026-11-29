# Plataforma gateway

Una plataforma de API gateway pequeña: publica tus servicios por una sola entrada y los protege con
autenticación, límites de peticiones y cuotas, e incluye una consola web para administrarlo todo. Está formada
por cinco proyectos que arrancan juntos con un solo comando.

> English version: [README.md](README.md)

## Arrancarla

Necesitas **Docker Desktop encendido** y una terminal **Bash** (Git Bash en Windows).

Primero crea tu archivo de configuración y pon en él tus contraseñas (no se sube a Git):

```bash
cp .env.example .env
```

```bash
./start-all.sh            # arranca todo
./start-all.sh --sample   # ...y carga los datos de ejemplo de desarrollo
./start-all.sh --build    # reconstruye primero las imágenes (tras cambiar código)
./start-all.sh --status   # qué está corriendo
./start-all.sh --stop     # detiene todo (los datos se conservan)
```

El script levanta MySQL y Redis, aplica los cambios de base de datos (Liquibase), levanta el gateway y luego
la API de administración, el servidor de seguridad y la consola, y espera a que todos estén sanos.

| Qué | URL | Notas |
|-----|-----|-------|
| Consola web | http://localhost:4200 | `ADMIN_USER` / `ADMIN_PASSWORD` de tu `.env` |
| Gateway | http://localhost:8080 | donde llaman los clientes |
| API de administración | http://localhost:9090/swagger-ui.html | Swagger |
| Servidor de seguridad | http://localhost:9091/swagger-ui.html | clientes OAuth2 y API keys, Swagger |

## Arrancarla con docker compose

También hay un solo `docker-compose.yml` en esta carpeta que levanta **todo** (MySQL, Redis, los scripts de base de
datos con Liquibase, el gateway, la API de administración, el servidor de seguridad y la consola). Lee por sí mismo
el `.env` de esta carpeta:

```bash
docker compose up -d --build                                       # arranca todo
LIQUIBASE_CONTEXTS=schema,sample docker compose up -d --build      # ...y carga los datos de ejemplo de desarrollo
docker compose ps                                                  # qué está corriendo
docker compose logs -f sbj-admin-gateway                           # el log de un servicio
docker compose down                                                # detiene y elimina los contenedores (los datos se conservan)
```

Compose espera a que cada paso esté sano (MySQL y Redis, luego termina Liquibase, luego los servicios, luego la
consola), así que un solo comando basta. Las URLs son las mismas de arriba.

Usa **una** sola forma de arrancar la plataforma, `./start-all.sh` o `docker compose`, no las dos a la vez: usan los
mismos nombres de contenedor, puertos y datos. Comparten la red y los volúmenes de datos, así que puedes pasar de
una a otra sin perder los datos, después de eliminar los contenedores de la primera (`docker compose down`, o
`docker rm -f sbj-gateway-mysql sbj-gateway-redis sbj-gateway-db sbj-gateway sbj-admin-gateway sbj-gateway-security angular-gateway`).
`docker compose down -v` **también borra los datos**.

## Configuración (`.env`)

Los archivos docker compose **no traen contraseñas propias**: todos leen el archivo `.env` de esta carpeta, y
`start-all.sh` no arranca sin él. `.env.example` es la plantilla que sí se sube; `.env` es tuyo y está en
`.gitignore`.

| Variable | Qué es |
|----------|--------|
| `MYSQL_ROOT_PASSWORD` | Contraseña de la base de datos. Se fija al crear el volumen: cambiarla después no cambia una base que ya existe |
| `ADMIN_USER`, `ADMIN_PASSWORD` | El primer administrador de la consola (solo se crea mientras no hay usuarios) |
| `ADMIN_OPENAPI_ALLOW_PRIVATE_HOSTS` | `true` deja que el import de OpenAPI lea direcciones privadas (desarrollo); usa `false` en otros lugares |
| `SIGNING_KEY_PASSWORD` | Cifra la llave que firma los tokens. **No la cambies después del primer arranque** |
| `JWT_KEY_ENCRYPTION_PASSWORD` | Cifra las llaves JWT guardadas en la base de datos (secretos HS256 y llaves públicas RS256, AES-256-GCM); la API de administración cifra y el gateway descifra, así que los dos reciben el mismo valor. **No la cambies después de guardar llaves**: no se podrían leer y habría que escribirlas de nuevo |
| `SECURITY_ISSUER` | URL pública del servidor de seguridad (el claim `iss` de sus tokens) |
| `DB_HOST`, `DB_NAME`, `DB_USER`, `GATEWAY_NETWORK` | Opcionales, con valor por defecto (ver `.env.example`) |

Para ejecutar un compose a mano, pásale el archivo: `docker compose --env-file ../.env up -d` (desde la carpeta de
ese proyecto).

## La consola

Todo se administra desde la consola web. La versión del pie de página es la de
[`angular-gateway/package.json`](angular-gateway/package.json).

| | |
|---|---|
| ![Login, con la opción de cambiar la contraseña](docs/images/01-login.png) | ![Resumen: cada ruta con las reglas que la protegen](docs/images/02-overview.png) |
| **Login.** Cualquiera puede cambiar su propia contraseña desde aquí. | **Overview.** Cada ruta con las reglas que la protegen. |
| ![Rutas con sus endpoints en forma de árbol](docs/images/03-routes.png) | ![Edición de una ruta y sus endpoints](docs/images/04-route-form.png) |
| **Routes.** Cada ruta es un servicio; expándela para ver sus endpoints. | **Formulario de ruta.** Prefijo, endpoints con sus métodos y, opcionalmente, autenticación y límites propios por endpoint. |
| ![Generador de JWT](docs/images/05-jwt-generator.png) | ![Límites de peticiones](docs/images/06-rate-limits.png) |
| **JWT generator.** Firma un token HS256 en el navegador; la clave nunca se envía. | **Rate limits.** Peticiones por segundo por IP, por llave, y cuotas diaria y mensual. |

![Usuarios de la consola (solo administradores)](docs/images/07-users.png)

**Users.** Solo los administradores ven esta página y pueden crear a otros usuarios.

## Los proyectos

| Proyecto | Qué es | Tecnología | Puerto |
|----------|--------|-----------|--------|
| [`sbj-gateway`](sbj-gateway) | El gateway: rutas, políticas y cuotas | Spring Boot 4.2, Spring Cloud Gateway 5.1 (reactivo), R2DBC, Redis | 8080 |
| [`sbj-admin-gateway`](sbj-admin-gateway) | API REST que administra la configuración del gateway y los usuarios de la consola | Spring Boot 4.2, MVC, JPA | 9090 |
| [`sbj-gateway-security`](sbj-gateway-security) | Servidor de autorización: clientes OAuth2, JWT (RS256) y API keys | Spring Authorization Server | 9091 |
| [`angular-gateway`](angular-gateway) | La consola web | Angular 22, Tailwind 4 | 4200 |
| [`sbj-gateway-db`](sbj-gateway-db) | La base de datos: todas las tablas y los datos de ejemplo | Liquibase | - |

Cada proyecto tiene su propio README (inglés y español) con el detalle, y un `CLAUDE.md` con notas para trabajar
en el código.

## Cómo encajan las partes

```mermaid
flowchart LR
    client([App cliente]) -->|"X-API-Key o JWT Bearer"| gw["sbj-gateway :8080"]
    gw -->|reenvía| svc[(Tus servicios)]
    user([Administrador]) --> ui["angular-gateway :4200"]
    ui -->|"/api/admin"| admin["sbj-admin-gateway :9090"]
    ui -->|"/api/security"| sec["sbj-gateway-security :9091"]
    client -.->|"client_credentials"| sec
    admin --> db[("MySQL gateway-db")]
    sec --> db
    gw -->|lee las reglas| db
    gw --> redis[("Redis: contadores")]
    admin -.->|"recarga ya"| gw
    lb["sbj-gateway-db (Liquibase)"] -->|crea las tablas| db
```

La API de administración escribe la configuración en MySQL; el gateway solo la lee. Tras un cambio, la API de
administración le pide al gateway que recargue, así se aplica de inmediato. Redis guarda los contadores de los
límites y cuotas, compartidos por todas las instancias del gateway.

## Por dónde pasa una petición

```mermaid
sequenceDiagram
    participant C as Cliente
    participant G as Gateway
    participant S as Tu servicio
    C->>G: GET /placeholder/posts/1
    G->>G: 1. Reglas de IP (permitir / denegar)
    G->>G: 2. Límite por IP (429)
    G->>G: 3. Headers obligatorios (400)
    G->>G: 4. Autenticación: API key o JWT (401)
    G->>G: 5. Límite por API key / usuario y cuotas diaria y mensual (429)
    G->>S: GET /posts/1 (se quita el prefijo)
    S-->>G: respuesta
    G-->>C: respuesta (+ X-Correlation-Id)
```

Un endpoint puede tener su propia autenticación, límites y cuotas; lo que deja vacío usa lo de su ruta.

## Publicar un servicio

En la consola, **Routes → New route**:

- **Prefix**: cómo llegan los clientes, por ejemplo `/placeholder`. Se quita antes de llamar al servicio.
- **Endpoints**: los paths y métodos que se exponen, por ejemplo `/posts/**` con GET y POST. Todo lo demás
  responde 404. También se pueden importar desde un documento OpenAPI.
- **Target path prefix** (opcional): un path que se antepone a lo que se envía al servicio, por ejemplo `/api`
  (`/jsonmock/countries` llega al servicio como `/api/countries`).
- **Timeout, reintentos y circuit breaker** del servicio.

Luego protégelo, en **Security**. Una ruta se puede proteger con **API key**, con **JWT** o con **ambos**
(modo *API key or JWT*: el cliente envía uno de los dos, el header `X-API-Key` o el token `Authorization: Bearer`).
Una ruta sin protección está abierta.

| Modo | El cliente envía | De dónde sale la credencial |
|------|------------------|-----------------------------|
| API key | header `X-API-Key: <llave>` | Página **API keys** (se muestra una sola vez) |
| JWT, HS256 | `Authorization: Bearer <token>` | Lo firmas con la clave de la ruta: página **JWT generator** |
| JWT, RS256 | `Authorization: Bearer <token>` | Un **cliente OAuth** lo pide al servidor de seguridad (`POST :9091/oauth2/token`, `client_credentials`) |
| API key o JWT | cualquiera de los dos anteriores | Sirve cualquiera de las credenciales anteriores |

Define sus límites en **Rate limits** (por IP, por llave o usuario, cuotas diaria y mensual). **CORS**,
**IP rules** y **Required headers** están en sus propias páginas.

**La llave de una ruta JWT depende del algoritmo** (página **Security**, campo *JWT key*):

- **HS256:** un secreto **propio**, de al menos 32 caracteres, que tú guardas: con él firmas los tokens.
- **RS256:** nunca una clave que inventes. Es la llave **pública** RSA (PEM, `-----BEGIN PUBLIC KEY-----`, de 2048
  bits o más) de quien emite los tokens. Para los tokens de los clientes OAuth de esta plataforma es la del servidor
  de seguridad (**http://localhost:9091/api/security/public-key.pem**): al crear una configuración y elegir RS256, el
  formulario la carga por ti en el campo. Cámbiala si los tokens los emite otro emisor.

La llave se guarda cifrada y no se vuelve a mostrar.

## Usuarios de la consola

El primer administrador se crea con `ADMIN_USER` / `ADMIN_PASSWORD` de tu `.env` cuando no hay usuarios. Después, los administradores crean a los demás en **Users**. Hay dos
roles: `ADMIN` (también administra los usuarios) y `USER` (solo administra el gateway). Cualquiera puede cambiar
su propia contraseña desde la pantalla de login. Tres contraseñas incorrectas seguidas bloquean al usuario 15
minutos.

## La base de datos

`sbj-gateway-db` es el único dueño del esquema: nada más crea tablas. Los cambios son scripts de Liquibase, de
dos tipos que se mantienen separados:

- **`schema`** (siempre se aplica): las tablas.
- **`sample`** (solo con `./start-all.sh --sample`): datos de desarrollo, como las rutas `sample`,
  `placeholder`, `dummyjson` y `jsonmock`.

Cada cambio tiene su script de rollback. Todo lo que agregues a la base de datos debe agregarse también ahí,
para poder reconstruirla desde cero. Ver [`sbj-gateway-db`](sbj-gateway-db/README.es.md).

## Trabajar en el código

| Proyecto | Compilar y probar |
|----------|-------------------|
| `sbj-gateway`, `sbj-admin-gateway`, `sbj-gateway-security` | `mvn clean verify` |
| `angular-gateway` | `npm install`, `npx ng test --watch=false`, `npx ng build` |
| `sbj-gateway-db` | `docker compose run --rm liquibase` (ver su README) |

Tras cambiar código ejecuta `./start-all.sh --build`.

Convenciones de todos los proyectos: código, comentarios, logs y mensajes en inglés; modificadores de acceso
explícitos; records de DTO que terminan en `Dto`; enums en `enums`; valores repetidos en constantes; sin clases
anidadas; Swagger en cada servicio REST; README bilingüe con diagramas.

## Conviene saber

- `docker compose down -v` (o borrar el volumen `sbj-gateway_mysql-data`) **borra la base de datos**. Después
  ejecuta `./start-all.sh --sample` para reconstruirla.
- El primer arranque del servidor de seguridad crea su llave de firma y la guarda cifrada con
  `SIGNING_KEY_PASSWORD`; no cambies esa contraseña después.
- Un cliente de una ruta con RS256 debe sacar su token del servidor de seguridad; los tokens HS256 los firmas
  tú. Una ruta acepta un solo algoritmo.
- Los contadores de peticiones y los intentos fallidos de acceso no se comparten entre servidores; los primeros
  viven en Redis, los últimos en memoria.
