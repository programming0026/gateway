# sbj-gateway-db

Database scripts of the gateway platform, managed with [Liquibase](https://www.liquibase.com/). One project owns
**every table** used by `sbj-gateway`, `sbj-admin-gateway` and `sbj-gateway-security`. The scripts that **create
tables** are kept apart from the scripts that **insert data**, and every script has its own **rollback** script.

> Spanish version: [README.es.md](README.es.md)

## Layout

```
sbj-gateway-db/
├── docker-compose.yml          runs Liquibase in a container (no installation needed)
├── pom.xml                     runs Liquibase with Maven (mvn liquibase:update)
├── liquibase.properties        settings for the Liquibase command line
└── src/main/resources/db/changelog/
    ├── db.changelog-master.yaml   includes the two changelogs below, tables first
    ├── changelog-schema.yaml      the changes that create tables   (context: schema)
    ├── changelog-data.yaml        the changes that insert data     (context: sample)
    ├── schema/                    CREATE TABLE scripts
    │   ├── gateway/               route, route_endpoint, rate_limit, cors_rule, audit_log,
    │   │                          route_security, api_key, ip_range_rule, required_header
    │   ├── security/              security_client, security_client_route,
    │   │                          security_signing_key, security_client_api_key
    │   └── admin/                 admin_user (users of the console)
    ├── data/                      INSERT scripts (development sample data)
    └── rollback/                  the script that UNDOES each one, same relative path
        ├── schema/...             DROP TABLE of schema/...
        └── data/...               DELETE of data/...
```

The scripts are plain SQL. The YAML changelogs say which script each change runs and which `rollback/` script
undoes it, e.g. `schema/gateway/003-rate-limit.sql` is undone by `rollback/schema/gateway/003-rate-limit.sql`.

## Contexts: tables first, data only when asked

| Context  | What it applies                     | Default |
|----------|-------------------------------------|---------|
| `schema` | the tables (`schema/`)              | yes     |
| `sample` | development sample data (`data/`)   | no      |

Nothing in `data/` runs unless you ask for it, so a production database never gets the sample route or its API key.

## Run it

`start-all` (in the parent folder) runs this project for you once MySQL is up: `start-all` applies the tables and
`start-all -Sample` also loads the sample data.

To run it by hand, the MySQL of `sbj-gateway` has to be running.

**With Docker (no Java needed):**

```bash
docker compose run --rm liquibase                                      # tables only
LIQUIBASE_CONTEXTS=schema,sample docker compose run --rm liquibase     # tables + sample data
docker compose run --rm liquibase status --verbose                     # what is pending
docker compose run --rm liquibase history                              # what was applied
```

(PowerShell: `$env:LIQUIBASE_CONTEXTS='schema,sample'; docker compose run --rm liquibase`.)

The password comes from the `.env` of the root folder (`MYSQL_ROOT_PASSWORD`, see `../.env.example`): run it with `docker compose --env-file ../.env run --rm liquibase`. Other variables (optional): `DB_HOST` (`mysql`), `DB_NAME` (`gateway-db`),
`DB_USER` (`root`), `GATEWAY_NETWORK` (`sbj-gateway_default`), `LIQUIBASE_CONTEXTS` (`schema`).

**With Maven (from NetBeans or a terminal)** against the MySQL published on `localhost:3306`:

```bash
mvn liquibase:update                                   # tables only
mvn liquibase:update -Ddb.contexts=schema,sample       # tables + sample data
mvn liquibase:status
```

The password is not in the `pom.xml`: it is read from the environment variable `MYSQL_ROOT_PASSWORD` (the one of your `.env`:
`set -a; source ../.env; set +a`) or given with `-Ddb.password=...`. Override the rest of the connection with
`-Ddb.url=... -Ddb.username=...`.

## Rollback

Liquibase runs the `rollback/` script of each change, the last change first. **Use the same contexts as the update**:
the sample data is skipped (not undone) unless `sample` is in the contexts.

```bash
LIQUIBASE_CONTEXTS=schema,sample docker compose run --rm liquibase rollback-count 1    # undo the last change
LIQUIBASE_CONTEXTS=schema,sample docker compose run --rm liquibase rollback-count 14   # undo everything (drops the tables!)
mvn liquibase:rollback -Dliquibase.rollbackCount=1 -Ddb.contexts=schema,sample
```

`rollback-count N` undoes the last N changes in the order they were **executed** (not the order of the files). The
`rollback/` scripts are plain SQL, so you can also read them or run them by hand. Undoing a table change drops the
table **and its data**: back up first on anything that is not a development database.

## How the changes are tracked

Liquibase records every applied change in the table `DATABASECHANGELOG` (and locks with `DATABASECHANGELOGLOCK`), so
a change runs once and running the update again does nothing. The checksum of an applied script is verified:

- **Never edit an applied change.** Add a script (`schema/gateway/010-...sql`), its undo script in `rollback/` and a
  change at the end of `changelog-schema.yaml` (or `changelog-data.yaml`). Example: a new column is a script with
  `ALTER TABLE ... ADD COLUMN` and a rollback with `ALTER TABLE ... DROP COLUMN`.
- Every table is created with `CREATE TABLE IF NOT EXISTS`, so the project can be run on a database that already
  has the tables: Liquibase adopts them and only records the changes.
- **No secrets in the scripts.** They are published with the code: never put a password, a key or a secret in
  them, not even a "development" one. Seed only what is public (routes, endpoints, limits). The sample routes
  are created **without security** (open, the default of the gateway): protect them in the console (page Security) with an API key, a JWT or both.

## Tables

```mermaid
erDiagram
    route ||--o{ route_endpoint : "name = route_name"
    route ||--o| rate_limit : "name = route_name"
    route ||--o| route_security : "name = route_name"
    route ||--o| cors_rule : "name = route_name"
    route ||--o{ api_key : "name = route_name"
    route ||--o{ ip_range_rule : "name = route_name (NULL = all)"
    route ||--o{ required_header : "name = route_name (NULL = all)"
    security_client ||--o{ security_client_route : "client_pk"
    security_client ||--o{ security_client_api_key : "client_pk"
    api_key ||--o| security_client_api_key : "api_key_id"
    route { bigint route_id PK
            varchar name UK
            varchar prefix
            varchar uri }
    route_endpoint { varchar route_name
                     varchar path
                     varchar auth_mode }
    audit_log { varchar actor
                varchar action
                varchar resource }
    security_signing_key { varchar kid PK }
    admin_user { varchar username UK
                 varchar role }
```

The tables are linked by the **route name** (no foreign key between them: the administration API keeps them in
sync). Only the security tables have real foreign keys.

## Conventions

English comments, one table per file (`<number>-<table>.sql`), every change with its rollback script, change ids
`<area>-<number>-<name>` (`gateway-003-rate-limit`), author `sbj-gateway`, `dbms: mysql`.
