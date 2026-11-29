# Gateway platform

A small API gateway platform: it publishes your services through one entry point and protects them with
authentication, request limits and quotas, and it comes with a web console to manage everything. It is made
of five projects that start together with a single command.

> Spanish version: [README.es.md](README.es.md)

## Start it

You need **Docker Desktop running** and a **Bash** shell (Git Bash on Windows).

First create your settings file and put your passwords in it (it is not committed):

```bash
cp .env.example .env
```

```bash
./start-all.sh            # start everything
./start-all.sh --sample   # ...and load the development sample data
./start-all.sh --build    # rebuild the images first (after changing code)
./start-all.sh --status   # what is running
./start-all.sh --stop     # stop everything (the data is kept)
```

The script starts MySQL and Redis, applies the database changes (Liquibase), starts the gateway and then the
administration API, the security server and the console, and waits until all of them are healthy.

| What | URL | Notes |
|------|-----|-------|
| Web console | http://localhost:4200 | `ADMIN_USER` / `ADMIN_PASSWORD` of your `.env` |
| Gateway | http://localhost:8080 | where the clients call |
| Administration API | http://localhost:9090/swagger-ui.html | Swagger |
| Security server | http://localhost:9091/swagger-ui.html | OAuth2 clients and API keys, Swagger |

## Start it with docker compose

There is also one `docker-compose.yml` in this folder that starts **everything** (MySQL, Redis, the database scripts
with Liquibase, the gateway, the admin API, the security server and the console). It reads the `.env` of this folder by
itself:

```bash
docker compose up -d --build                                       # start everything
LIQUIBASE_CONTEXTS=schema,sample docker compose up -d --build      # ...and load the development sample data
docker compose ps                                                  # what is running
docker compose logs -f sbj-admin-gateway                           # the log of one service
docker compose down                                                # stop and remove the containers (the data is kept)
```

Compose waits for each step to be healthy (MySQL and Redis, then Liquibase finishes, then the services, then the
console), so one command is enough. The URLs are the same ones as above.

Use **one** way to start the platform, `./start-all.sh` or `docker compose`, not both at the same time: they use the
same container names, ports and data. They share the network and the data volumes, so you can switch from one to the
other without losing the data, after removing the containers of the first one (`docker compose down`, or
`docker rm -f sbj-gateway-mysql sbj-gateway-redis sbj-gateway-db sbj-gateway sbj-admin-gateway sbj-gateway-security angular-gateway`).
`docker compose down -v` also **deletes the data**.

## Settings (`.env`)

The docker compose files have **no passwords of their own**: they all read the `.env` file of this folder, and
`start-all.sh` refuses to start without it. `.env.example` is the template that is committed; `.env` is yours and is
in `.gitignore`.

| Variable | What it is |
|----------|-----------|
| `MYSQL_ROOT_PASSWORD` | Password of the database. It is set when the database volume is created: changing it later does not change an existing database |
| `ADMIN_USER`, `ADMIN_PASSWORD` | The first administrator of the console (only created while there are no users) |
| `ADMIN_OPENAPI_ALLOW_PRIVATE_HOSTS` | `true` lets the OpenAPI import read private addresses (development); use `false` elsewhere |
| `SIGNING_KEY_PASSWORD` | Encrypts the key that signs the tokens. **Do not change it after the first start** |
| `JWT_KEY_ENCRYPTION_PASSWORD` | Encrypts the JWT keys saved in the database (HS256 secrets and RS256 public keys, AES-256-GCM); the admin API encrypts and the gateway decrypts, so both get the same value. **Do not change it after saving keys**: they could not be read and would have to be entered again |
| `SECURITY_ISSUER` | Public URL of the security server (the `iss` claim of its tokens) |
| `DB_HOST`, `DB_NAME`, `DB_USER`, `GATEWAY_NETWORK` | Optional, with a default (see `.env.example`) |

To run a compose file by hand, give it the file: `docker compose --env-file ../.env up -d` (from the folder of that
project).

## The console

Everything is managed from the web console. The version in the footer is the one of
[`angular-gateway/package.json`](angular-gateway/package.json).

| | |
|---|---|
| ![Sign in, with the option to change the password](docs/images/01-login.png) | ![Overview: every route with the rules that protect it](docs/images/02-overview.png) |
| **Sign in.** Anyone can change their own password from here. | **Overview.** Every route with the rules that protect it. |
| ![Routes with their endpoints as a tree](docs/images/03-routes.png) | ![Editing a route and its endpoints](docs/images/04-route-form.png) |
| **Routes.** Each route is a service; expand it to see its endpoints. | **Route form.** Prefix, endpoints with their methods, and optional own authentication and limits per endpoint. |
| ![JWT generator](docs/images/05-jwt-generator.png) | ![Rate limits](docs/images/06-rate-limits.png) |
| **JWT generator.** Signs an HS256 token in the browser; the key is never sent. | **Rate limits.** Requests per second per IP, per key, and daily and monthly quotas. |

![Users of the console (administrators only)](docs/images/07-users.png)

**Users.** Only administrators see this page and can create other users.

## The projects

| Project | What it is | Stack | Port |
|---------|-----------|-------|------|
| [`sbj-gateway`](sbj-gateway) | The gateway: routes, policies and quotas | Spring Boot 4.2, Spring Cloud Gateway 5.1 (reactive), R2DBC, Redis | 8080 |
| [`sbj-admin-gateway`](sbj-admin-gateway) | REST API that manages the gateway configuration and the console users | Spring Boot 4.2, MVC, JPA | 9090 |
| [`sbj-gateway-security`](sbj-gateway-security) | Authorization server: OAuth2 clients, JWT (RS256) and API keys | Spring Authorization Server | 9091 |
| [`angular-gateway`](angular-gateway) | The web console | Angular 22, Tailwind 4 | 4200 |
| [`sbj-gateway-db`](sbj-gateway-db) | The database: every table and the sample data | Liquibase | - |

Each project has its own README (English and Spanish) with the details, and a `CLAUDE.md` with notes for
working on the code.

## How the parts fit

```mermaid
flowchart LR
    client([Client app]) -->|"X-API-Key or Bearer JWT"| gw["sbj-gateway :8080"]
    gw -->|forwards| svc[(Your services)]
    user([Administrator]) --> ui["angular-gateway :4200"]
    ui -->|"/api/admin"| admin["sbj-admin-gateway :9090"]
    ui -->|"/api/security"| sec["sbj-gateway-security :9091"]
    client -.->|"client_credentials"| sec
    admin --> db[("MySQL gateway-db")]
    sec --> db
    gw -->|reads the rules| db
    gw --> redis[("Redis: counters")]
    admin -.->|"reload now"| gw
    lb["sbj-gateway-db (Liquibase)"] -->|creates the tables| db
```

The administration API writes the configuration to MySQL; the gateway only reads it. After a change the
administration API asks the gateway to reload, so it applies at once. Redis keeps the counters of the request
limits and quotas, shared by every instance of the gateway.

## What a request goes through

```mermaid
sequenceDiagram
    participant C as Client
    participant G as Gateway
    participant S as Your service
    C->>G: GET /placeholder/posts/1
    G->>G: 1. IP rules (allow / deny)
    G->>G: 2. Limit per IP (429)
    G->>G: 3. Required headers (400)
    G->>G: 4. Authentication: API key or JWT (401)
    G->>G: 5. Limit per API key / user, and daily and monthly quotas (429)
    G->>S: GET /posts/1 (the prefix is removed)
    S-->>G: response
    G-->>C: response (+ X-Correlation-Id)
```

An endpoint can have its own authentication, limits and quotas; what it leaves empty uses the ones of its route.

## Publish a service

In the console, **Routes → New route**:

- **Prefix**: how the clients reach it, e.g. `/placeholder`. It is removed before calling the service.
- **Endpoints**: the paths and methods that are exposed, e.g. `/posts/**` with GET and POST. Anything else
  answers 404. You can also import them from an OpenAPI document.
- **Target path prefix** (optional): a path added in front of what is sent to the service, e.g. `/api`
  (`/jsonmock/countries` reaches the service as `/api/countries`).
- **Timeout, retries and circuit breaker** for the service.

Then protect it, in **Security**. A route can be protected with an **API key**, with a **JWT**, or with **both**
(mode *API key or JWT*: the client sends either one, the `X-API-Key` header or the `Authorization: Bearer` token).
A route without protection is open.

| Mode | The client sends | Where the credential comes from |
|------|------------------|---------------------------------|
| API key | header `X-API-Key: <key>` | **API keys** page (shown once) |
| JWT, HS256 | `Authorization: Bearer <token>` | You sign it with the key of the route: page **JWT generator** |
| JWT, RS256 | `Authorization: Bearer <token>` | An **OAuth client** asks the security server (`POST :9091/oauth2/token`, `client_credentials`) |
| API key or JWT | either of the two above | Any of the credentials above works |

Set its limits in **Rate limits** (per IP, per key or user, daily and monthly quotas). **CORS**, **IP rules**
and **Required headers** are in their own pages.

**The key of a JWT route depends on the algorithm** (page **Security**, field *JWT key*):

- **HS256:** a secret **of your own**, at least 32 characters, that you keep: you sign the tokens with it.
- **RS256:** never a key you make up. It is the RSA **public** key (PEM, `-----BEGIN PUBLIC KEY-----`, 2048 bits or
  more) of whoever issues the tokens. For the tokens of the OAuth clients of this platform it is the one of the
  security server (**http://localhost:9091/api/security/public-key.pem**): when you create a configuration and choose
  RS256, the form loads it for you into the field. Replace it if the tokens come from another issuer.

The key is stored encrypted and is never shown again.

## Users of the console

The first administrator is created from `ADMIN_USER` / `ADMIN_PASSWORD` of your `.env` when there are no users. After that, administrators create the other users in **Users**.
There are two roles: `ADMIN` (also manages the users) and `USER` (manages the gateway only). Anyone can change
their own password from the sign in page. Three wrong passwords in a row lock a user name for 15 minutes.

## The database

`sbj-gateway-db` is the only owner of the schema: nothing else creates tables. The changes are Liquibase
scripts, in two kinds that are kept apart:

- **`schema`** (always applied): the tables.
- **`sample`** (only with `./start-all.sh --sample`): development data, such as the routes `sample`,
  `placeholder`, `dummyjson` and `jsonmock`.

Every change has its rollback script. Whatever you add to the database must also be added there, so a new
database can be rebuilt from zero. See [`sbj-gateway-db`](sbj-gateway-db/README.md).

## Working on the code

| Project | Build and test |
|---------|----------------|
| `sbj-gateway`, `sbj-admin-gateway`, `sbj-gateway-security` | `mvn clean verify` |
| `angular-gateway` | `npm install`, `npx ng test --watch=false`, `npx ng build` |
| `sbj-gateway-db` | `docker compose run --rm liquibase` (see its README) |

After changing code run `./start-all.sh --build`.

Conventions of all the projects: English code, comments, logs and messages; explicit access modifiers;
DTO records ending in `Dto`; enums in `enums`; repeated values in constants; no nested classes; Swagger on
every REST service; bilingual README with diagrams.

## Good to know

- `docker compose down -v` (or deleting the `sbj-gateway_mysql-data` volume) **erases the database**. Run
  `./start-all.sh --sample` afterwards to rebuild it.
- The first start of the security server creates its signing key and stores it encrypted with
  `SIGNING_KEY_PASSWORD`; do not change that password afterwards.
- A client of a route that uses RS256 must get its token from the security server; HS256 tokens are signed by
  you. A route accepts one algorithm.
- The request counters and the failed sign in attempts are not shared between servers; the first ones live in
  Redis, the last ones in memory.
