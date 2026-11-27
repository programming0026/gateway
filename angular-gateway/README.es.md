# angular-gateway

🌐 **Idioma: Español** | [English](README.md)

## Introducción

`angular-gateway` es la consola web del gateway. Administra, mediante la API REST de [sbj-admin-gateway](../sbj-admin-gateway), todo lo que [sbj-gateway](../sbj-gateway) lee de su base de datos:

- **Overview:** las rutas agrupadas con sus reglas (seguridad, rate limit, API keys, reglas de IP y headers obligatorios), expandibles, con búsqueda y filtros (todas / protegidas / abiertas).
- **Routes, IP rules, Rate limits, Security, API keys, OAuth clients y Required headers:** una página por recurso con tabla paginada, búsqueda y diálogos para crear, editar y borrar.
- **CORS:** qué páginas web (orígenes) pueden llamar cada ruta desde un navegador (o todas); el gateway lo aplica de inmediato.
- **Rutas como árbol:** cada ruta muestra su prefijo y su número de endpoints; la flecha expande los endpoints (métodos y path público). El formulario de la ruta tiene un *Prefix* y un editor de *Endpoints*: una fila por path con sus propios métodos y un interruptor de activo, y se previsualiza el path público mientras escribes.
- **Política propia por endpoint:** en el formulario de la ruta cada endpoint tiene una sección plegable *Own authentication, limits and quotas* (autenticación, solicitudes por segundo y burst por IP y por llamador, cuota por día y por mes). Lo que queda vacío usa lo de la ruta; el árbol muestra lo que cada endpoint fija por sí mismo.
- **Import OpenAPI** (botón de la página Routes; por defecto una ruta cuyos endpoints son las operaciones del documento): descarga un documento OpenAPI/Swagger desde una URL, o pégalo/súbelo; elige el prefijo de la ruta y una ruta para toda la API o una por operación; revisa el preview (rutas, métodos, seguridad, headers obligatorios, qué ya existe) y confirma.
- **Audit log:** página de solo lectura con quién creó, actualizó o borró qué mediante la API de administración (nunca los datos de la petición).
- **Las API keys** las genera el servidor; el valor de la key se muestra **una sola vez**, en un diálogo con botón de copiar.
- **OAuth clients** (se administran en [sbj-gateway-security](../sbj-gateway-security)): registra las aplicaciones que obtienen access tokens JWT, elige las rutas que puede usar cada una, rota su secret (se muestra una vez) y consulta o revoca las API keys que generaron.
- **Tema claro y oscuro:** sigue la preferencia del sistema la primera vez y recuerda la elección.

Construido con **Angular 22** (componentes standalone, signals, zoneless), **TypeScript 6** y **Tailwind CSS 4**.

## Requisitos

- Node.js 22.22+, 24.15+ o 26+ (lo exige Angular 22) y npm
- Un sbj-admin-gateway en ejecución (por defecto `http://localhost:9090`) y sus credenciales de administrador
- Un sbj-gateway-security en ejecución (por defecto `http://localhost:9091`) para la página de OAuth clients. Tiene su propio administrador
- Docker (opcional, para ejecutar la imagen de producción)

> Angular 22 necesita TypeScript `>=6.0 <6.1`; no actualices a TypeScript 7 hasta que Angular lo soporte.

## Instalación

```bash
npm install
npm start            # http://localhost:4200
```

`ng serve` hace proxy de `/api/admin/` hacia `http://localhost:9090` y de `/api/security/` hacia `http://localhost:9091` (ver `proxy.conf.json`), por lo que no hay que configurar CORS. Inicia sesión con un usuario de la consola: el primer administrador se crea con `ADMIN_USER` / `ADMIN_PASSWORD` de sbj-admin-gateway y luego crea a los demás en la página *Users* (solo administradores). La pantalla de login también permite a cualquiera cambiar su propia contraseña.

- **Generador de JWT** (`/jwt-generator`): crea un token HS256 para las rutas que usan JWT con ese algoritmo. Le das la clave de la ruta (mínimo 32 bytes), el sujeto (`sub`), la vigencia (`exp`) y, opcionalmente, más claims en JSON, y muestra el token con su header y payload y un botón de copiar. Se firma en el navegador con Web Crypto: **la clave nunca se envía ni se guarda**. Los tokens de los clientes OAuth (RS256) los emite el servidor de seguridad, no esta página.

| Comando | Qué hace |
|---|---|
| `npm start` | Servidor de desarrollo con el proxy de la API |
| `npm run build` | Build de producción en `dist/angular-gateway/browser` |
| `npm test` | Tests unitarios (Vitest) |

### Docker

Levanta primero el stack de sbj-gateway y luego sbj-admin-gateway y sbj-gateway-security (ambos compose crean/usan la red `sbj-gateway_default`), y después:

```bash
docker compose up --build -d      # http://localhost:4200
```

La imagen es multi-stage: Node compila la aplicación y un nginx sin privilegios la sirve y hace proxy de `/api/security/` hacia el contenedor `sbj-gateway-security:9091` y de `/api/` hacia el contenedor `sbj-admin-gateway:9090`.

## Documentación de Swagger

No aplica: este proyecto no expone ningún servicio. La API que consume está documentada con Swagger en sbj-admin-gateway (`http://localhost:9090/swagger-ui.html`).

## Arquitectura

```
src/app
├── core/        cliente de la API, sesión (credenciales Basic), interceptor, guards, tema, avisos, helpers
├── shared/      UI reutilizable: icono, modal, menú desplegable, paginador, status dot, avisos, selector de tema
└── features/
    ├── login/    página de inicio de sesión
    ├── shell/    layout (navegación, barra superior)
    ├── overview/ rutas agrupadas con sus reglas
    └── crud/     página genérica listar/crear/editar/borrar + la definición de cada recurso
```

- **Una sola página CRUD genérica.** `features/crud/resources.ts` describe cada recurso (columnas, campos del formulario, cómo un formulario se convierte en una petición a la API). `CrudPage` y `ResourceForm` dibujan cualquiera de ellos, así que agregar un recurso es una entrada nueva, no una página nueva. Los campos condicionales (la llave JWT solo en los modos JWT), la validación y el mapeo de errores del servidor a campos los resuelve el formulario.
- **Dos sesiones.** Ambas APIs usan HTTP Basic pero cada una tiene su propio administrador. Inicias sesión en la API de administración; las mismas credenciales se prueban después en silencio contra la API de seguridad y, si ahí no son válidas, la página de OAuth clients pide las suyas (un diálogo; también las pide de nuevo si más tarde se rechazan, sin cerrar tu sesión). El interceptor agrega a cada API sus propias credenciales, y un `401` de la API de administración cierra la sesión mientras que uno de la API de seguridad solo olvida sus credenciales. Se comprueban contra la API y se guardan en `sessionStorage` (se borran al cerrar la pestaña). El interceptor las agrega solo a las llamadas a `/api/` y cierra la sesión ante un `401`.
- **Tema.** Todos los colores salen de variables CSS (`src/styles.css`); la clase `dark` en `<html>` las cambia, por eso los componentes no necesitan variantes `dark:`. Un script en `index.html` aplica el tema antes de que arranque Angular (sin parpadeo).
- **Secretos.** La llave JWT de una ruta es de solo escritura (el formulario la muestra vacía y la API nunca la devuelve) y una API key nueva se muestra una única vez.
- **Mismo origen.** El navegador siempre habla con su propio origen y el dev server / nginx hacen proxy de `/api/` (conservando el header `Host`), por lo que la API de administración ve llamadas del mismo origen y no se necesita CORS. La clave del proxy es `/api/` con la barra porque `/api` también atraparía la página `/api-keys`.
- **Límites.** El overview carga los primeros 100 elementos de cada recurso (avisa cuando hay más); las páginas de cada recurso se paginan en el servidor.

## Diagramas

### Diagrama de clases

```mermaid
classDiagram
    class App
    class Shell
    class Login
    class Overview
    class CrudPage
    class ResourceForm
    class SecretDialog
    class SecurityLogin
    class ClientKeysDialog
    class AuthService
    class AdminApi
    class ThemeService
    class ToastService
    class ResourceConfig {
        <<interface>>
    }
    class Modal
    class Pager
    class DropdownMenu
    App --> Shell : rutas
    App --> Login : rutas
    Shell --> Overview : rutas
    Shell --> CrudPage : rutas
    Overview --> AdminApi
    Overview --> DropdownMenu
    Overview --> Pager
    CrudPage --> AdminApi
    CrudPage --> ResourceConfig : definición del recurso
    CrudPage --> ResourceForm : crear / editar
    CrudPage --> SecretDialog : API key mostrada una vez
    CrudPage --> Pager
    CrudPage --> SecurityLogin : credenciales del servidor de seguridad
    CrudPage --> ClientKeysDialog : keys de un cliente OAuth
    SecurityLogin --> AuthService
    ClientKeysDialog --> AdminApi
    CrudPage --> ToastService
    ResourceForm --> Modal
    ResourceForm --> AdminApi
    SecretDialog --> Modal
    Login --> AuthService
    AdminApi ..> AuthService : el interceptor agrega las credenciales
    App --> ThemeService
```

### Diagrama de secuencia: generar una API key

```mermaid
sequenceDiagram
    participant U as Administrador
    participant P as CrudPage
    participant F as ResourceForm
    participant A as AdminApi
    participant S as sbj-admin-gateway
    U->>P: New API key
    P->>F: abre el formulario (config + rutas)
    U->>F: elige la ruta y envía
    F->>F: valida los campos
    F->>A: create('api-keys', request)
    A->>S: POST /api/admin/gateway/api-keys (Authorization: Basic)
    S-->>A: 201 + key generada (única vez)
    A-->>F: respuesta
    F-->>P: saved(respuesta)
    P->>U: diálogo con la key y botón de copiar
    P->>A: recarga la lista (la key no aparece)
```

## Versión

La consola muestra su versión en el pie de página. Es la `version` de [`package.json`](package.json) (se lee al compilar la aplicación), así que para publicar otra se cambia ahí: `npm version 1.1.0 --no-git-tag-version`.

## Autor

Java Universe
