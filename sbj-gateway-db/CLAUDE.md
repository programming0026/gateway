# sbj-gateway-db

Liquibase project with the SQL of the whole platform (no application code). Read `README.md` for how to run it.

## Rules

- Tables and data are separate: `changelog-schema.yaml` (context `schema`, the default; scripts in `schema/`) and `changelog-data.yaml` (context `sample`, development only, never default; scripts in `data/`). `db.changelog-master.yaml` includes the schema first.
- Every change is a plain SQL script plus its undo script in `rollback/` with the SAME relative path (`schema/gateway/003-x.sql` <-> `rollback/schema/gateway/003-x.sql`), wired in the YAML with `sqlFile` under `changes` and under `rollback`. One table per file. English comments.
- NEVER edit a change that was already applied (Liquibase checks the checksum): add a script, its rollback script and a change at the END of the YAML. The YAML lists every change explicitly (no `includeAll`), so the order is visible.
- Tables use `CREATE TABLE IF NOT EXISTS` and sample data `INSERT IGNORE`, so the project adopts a database that already has them (the old `sbj-gateway/scripts/*.sql`). Keep that.
- EVERYTHING that is added to the database (routes, endpoints, security, API keys, rules...) must also be added here as a `sample` data script + rollback, so a new database can be rebuilt with `./start-all.sh --sample`. NEVER put a secret in a script, not even a "development" one: the scripts are published (GitHub) with the code. So these are NOT seeded: users and passwords (the first administrator comes from `ADMIN_USER`/`ADMIN_PASSWORD`, the rest are made in the console), JWT keys (HS256 secrets or any private key), the signing key of the security server and OAuth client secrets. Seed only public values (routes, endpoints, limits): not even the hash of an API key, a guessable key is as good as a password. So the sample routes are seeded WITHOUT security: no `route_security` row, no `api_key` row (the gateway default is `NONE`, the route is open until it is protected in the console). Do not seed a protection without its key either: a JWT route with no key answers 500.
- The compose files have NO passwords of their own: they read the `.env` of the root folder (`MYSQL_ROOT_PASSWORD` is required, `${VAR:?message}`), which `start-all.sh` passes with `--env-file`. `.env` is ignored by git, `.env.example` is committed: a new setting goes in both.
- The two changelogs (`changelog-schema.yaml`, `changelog-data.yaml`) start with `logicalFilePath: changelog/<file>`: Liquibase identifies a change by id + author + FILE NAME, and Docker (`/liquibase/changelog`) and Maven (`db/changelog`) use different paths, so without it each one would apply the changes again. Keep it in a new changelog file too.
- `pom.xml` has no password: `db.password` is `${env.MYSQL_ROOT_PASSWORD}` (or `-Ddb.password`).
- A change to a table needs the matching change in the JPA entity (`sbj-admin-gateway`), the R2DBC model (`sbj-gateway`) or the security repository: SQL first.
- Rollback and status honour the contexts: use the same ones as the update (`schema,sample`) or the sample change is skipped. `rollback-count N` undoes the last N by EXECUTION order, not by file order (on a database adopted together with its sample data, the data change is not the last one).

## Verified

Docker and Maven runs on an empty MySQL 8.4: 14 schema changes + 2 data changes, a second run does nothing, columns and indexes equal the ones built by the old scripts (108 columns). A database created by the old scripts (with its sample row) is adopted without errors, also the live development one (data intact). `rollback-count` undoes the data and the tables and the update restores them. The Docker image has no MySQL driver: `INSTALL_MYSQL=true` downloads it at start (needs internet).

## Wiring

`start-all` starts MySQL + Redis, runs `docker compose run --rm liquibase` here (`-Sample` / `--sample` adds the `sample` context), then starts the gateway and the rest. This project is the ONLY owner of the schema: `sbj-gateway/docker-compose.yml` mounts no SQL and `sbj-gateway-security` has no `spring.sql.init`. Without running this project first, MySQL is empty and the three applications fail.
