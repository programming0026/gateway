# sbj-gateway-db

Scripts de base de datos de la plataforma gateway, administrados con [Liquibase](https://www.liquibase.com/). Un solo
proyecto es dueño de **todas las tablas** que usan `sbj-gateway`, `sbj-admin-gateway` y `sbj-gateway-security`. Los
scripts que **crean tablas** están separados de los que **insertan datos**, y cada script tiene su propio script de
**rollback**.

> English version: [README.md](README.md)

## Estructura

```
sbj-gateway-db/
├── docker-compose.yml          ejecuta Liquibase en un contenedor (no hay que instalar nada)
├── pom.xml                     ejecuta Liquibase con Maven (mvn liquibase:update)
├── liquibase.properties        configuración para la línea de comandos de Liquibase
└── src/main/resources/db/changelog/
    ├── db.changelog-master.yaml   incluye los dos changelogs, primero las tablas
    ├── changelog-schema.yaml      los cambios que crean tablas    (contexto: schema)
    ├── changelog-data.yaml        los cambios que insertan datos  (contexto: sample)
    ├── schema/                    scripts CREATE TABLE
    │   ├── gateway/               route, route_endpoint, rate_limit, cors_rule, audit_log,
    │   │                          route_security, api_key, ip_range_rule, required_header
    │   ├── security/              security_client, security_client_route,
    │   │                          security_signing_key, security_client_api_key
    │   └── admin/                 admin_user (users of the console)
    ├── data/                      scripts INSERT (datos de ejemplo de desarrollo)
    └── rollback/                  el script que DESHACE cada uno, con la misma ruta relativa
        ├── schema/...             DROP TABLE de schema/...
        └── data/...               DELETE de data/...
```

Los scripts son SQL normal. Los changelogs YAML dicen qué script ejecuta cada cambio y qué script de `rollback/` lo
deshace; por ejemplo `schema/gateway/003-rate-limit.sql` se deshace con `rollback/schema/gateway/003-rate-limit.sql`.

## Contextos: primero las tablas, los datos solo si los pides

| Contexto | Qué aplica                              | Por defecto |
|----------|-----------------------------------------|-------------|
| `schema` | las tablas (`schema/`)                  | sí          |
| `sample` | datos de ejemplo de desarrollo (`data/`)| no          |

Nada de `data/` se ejecuta si no lo pides, así una base de producción nunca recibe la ruta de ejemplo ni su API key.

## Ejecutarlo

`start-all` (en la carpeta superior) ejecuta este proyecto por ti cuando MySQL ya está arriba: `start-all` aplica las
tablas y `start-all -Sample` carga también los datos de ejemplo.

Para ejecutarlo a mano, el MySQL de `sbj-gateway` debe estar corriendo.

**Con Docker (no necesita Java):**

```bash
docker compose run --rm liquibase                                      # solo tablas
LIQUIBASE_CONTEXTS=schema,sample docker compose run --rm liquibase     # tablas + datos de ejemplo
docker compose run --rm liquibase status --verbose                     # qué falta por aplicar
docker compose run --rm liquibase history                              # qué se aplicó
```

(PowerShell: `$env:LIQUIBASE_CONTEXTS='schema,sample'; docker compose run --rm liquibase`.)

La contraseña sale del `.env` de la carpeta raíz (`MYSQL_ROOT_PASSWORD`, ver `../.env.example`): ejecútalo con `docker compose --env-file ../.env run --rm liquibase`. Otras variables (opcionales): `DB_HOST` (`mysql`), `DB_NAME` (`gateway-db`),
`DB_USER` (`root`), `GATEWAY_NETWORK` (`sbj-gateway_default`), `LIQUIBASE_CONTEXTS` (`schema`).

**Con Maven (desde NetBeans o una terminal)** contra el MySQL publicado en `localhost:3306`:

```bash
mvn liquibase:update                                   # solo tablas
mvn liquibase:update -Ddb.contexts=schema,sample       # tablas + datos de ejemplo
mvn liquibase:status
```

La contraseña no está en el `pom.xml`: se lee de la variable de entorno `MYSQL_ROOT_PASSWORD` (la de tu `.env`:
`set -a; source ../.env; set +a`) o se pasa con `-Ddb.password=...`. El resto de la conexión se cambia con
`-Ddb.url=... -Ddb.username=...`.

## Rollback

Liquibase ejecuta el script de `rollback/` de cada cambio, empezando por el último. **Usa los mismos contextos que en
la actualización**: los datos de ejemplo se omiten (no se deshacen) si `sample` no está en los contextos.

```bash
LIQUIBASE_CONTEXTS=schema,sample docker compose run --rm liquibase rollback-count 1    # deshace el último cambio
LIQUIBASE_CONTEXTS=schema,sample docker compose run --rm liquibase rollback-count 14   # deshace todo (¡borra las tablas!)
mvn liquibase:rollback -Dliquibase.rollbackCount=1 -Ddb.contexts=schema,sample
```

`rollback-count N` deshace los últimos N cambios en el orden en que se **ejecutaron** (no el orden de los archivos).
Los scripts de `rollback/` son SQL normal, así que también puedes leerlos o ejecutarlos a mano. Deshacer el cambio de
una tabla borra la tabla **y sus datos**: haz respaldo antes en cualquier base que no sea de desarrollo.

## Cómo se registran los cambios

Liquibase anota cada cambio aplicado en la tabla `DATABASECHANGELOG` (y usa `DATABASECHANGELOGLOCK` como candado), así un
cambio se ejecuta una sola vez y repetir la actualización no hace nada. Se verifica el checksum de los scripts ya aplicados:

- **Nunca edites un cambio ya aplicado.** Agrega un script (`schema/gateway/010-...sql`), su script de deshacer en
  `rollback/` y un cambio al final de `changelog-schema.yaml` (o `changelog-data.yaml`). Ejemplo: una columna nueva es un
  script con `ALTER TABLE ... ADD COLUMN` y un rollback con `ALTER TABLE ... DROP COLUMN`.
- Cada tabla se crea con `CREATE TABLE IF NOT EXISTS`, por lo que el proyecto se puede ejecutar sobre una base que ya
  tiene las tablas: Liquibase las adopta y solo registra los cambios.
- **Sin secretos en los scripts.** Se publican junto al código: nunca pongas en ellos una contraseña, una llave ni un
  secreto, ni siquiera uno "de desarrollo". Solo lo público (rutas, endpoints, límites). Las rutas de
  ejemplo se crean **sin seguridad** (abiertas, el valor por defecto del gateway): protégelas en la consola (página Security) con API key, JWT o ambos.

## Tablas

```mermaid
erDiagram
    route ||--o{ route_endpoint : "name = route_name"
    route ||--o| rate_limit : "name = route_name"
    route ||--o| route_security : "name = route_name"
    route ||--o| cors_rule : "name = route_name"
    route ||--o{ api_key : "name = route_name"
    route ||--o{ ip_range_rule : "name = route_name (NULL = todas)"
    route ||--o{ required_header : "name = route_name (NULL = todas)"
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

Las tablas se enlazan por el **nombre de la ruta** (sin llaves foráneas entre ellas: la API de administración las
mantiene sincronizadas). Solo las tablas de seguridad tienen llaves foráneas reales.

## Convenciones

Comentarios en inglés, un archivo por tabla (`<número>-<tabla>.sql`), todo cambio con su script de rollback, ids de
cambio `<área>-<número>-<nombre>` (`gateway-003-rate-limit`), autor `sbj-gateway`, `dbms: mysql`.
