# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Stack

Angular 22.3 (standalone components, signals, zoneless, `ChangeDetectionStrategy.OnPush`), TypeScript 6.0 (Angular 22 requires `>=6.0 <6.1`: do NOT upgrade to TypeScript 7), Tailwind CSS 4 (via `@tailwindcss/postcss`, `.postcssrc.json`), Vitest for unit tests. Node 22.22+/24.15+/26+. It is the web console of the sibling projects `../sbj-admin-gateway` (REST API it consumes) and `../sbj-gateway`. Not under git.

## Commands

- `npm install`, `npm start` (dev server on 4200; proxies `/api/` to `http://localhost:9090`)
- `npm run build` (output in `dist/angular-gateway/browser`), `npm test` (add `-- --watch=false` for a single run)
- Docker: start the `../sbj-gateway` and `../sbj-admin-gateway` compose stacks first, then `docker compose up --build -d` (nginx on 4200)

## Conventions

Same rules as the other projects: English messages and comments, explicit types on public members, no nested classes, repeated values in `core/constants.ts`, bilingual README (`README.md` / `README.es.md`) with UML diagrams. Prettier config is the project's (`.prettierrc`: 100 columns, single quotes); run `npx prettier --write "src/**/*.{ts,html,css}"`. File names have no `.component` suffix (`crud-page.ts` -> `CrudPage`); templates are inline.

## Architecture

- `core/`: `AdminApi` (generic REST client of `/api/admin/gateway/<resource>`), `AuthService` (HTTP Basic credentials kept in `sessionStorage`, validated by `GET /users/me`, which also gives the role; `isAdmin()`, `changePassword()`), `auth-interceptor` (adds `Authorization` to `/api/` calls only; a 401 with a stored session logs out), guards, `ThemeService`, `ToastService`, `format.ts` (dates, error extraction), `models.ts` (mirror of the admin API DTOs).
- `features/crud/resources.ts` is the heart of the app: each resource (routes, ip-range-rules, rate-limits, route-securities, api-keys, required-headers) is a `ResourceConfig` (columns, form fields with `visibleWhen`/`createOnly`, `toForm`, `toRequest`, optional `createdSecret`). `CrudPage` (list/paging/search/delete) and `ResourceForm` (dynamic reactive form) render any of them; routes are generated from `RESOURCE_LIST` and the resource key arrives as an input through `withComponentInputBinding` (route `data`). `?create=1` opens the create dialog (used by the overview's Manage menu).
- `features/overview/`: routes grouped with their rules; loads the first 100 items of each of the 6 resources with `forkJoin` and groups client side (`overview-model.ts`, pure functions, unit tested).
- Route endpoints: the `routes` resource has a `prefix` field and an `endpoints` field of the custom type `endpoints` (a list value, like `routes`; `ResourceForm` renders the rows and `endpoints.ts` holds the pure rules: `validateEndpoints`, `publicPath`, `legacyEndpoints`...). `ResourceConfig.details` makes the rows of a resource expandable (tree lines under the row; only the routes use it). `stripPrefix` is only shown without a prefix (with one, the API works it out). A route the API returns without endpoints is shown in the form as one endpoint per comma separated pattern.
- Endpoint policy in the form: `EndpointFormValue` keeps the numbers as texts ('' = the route's); `toEndpointRequest` sends `authMode: null` / `limits: null` when nothing is set; `validateEndpoints` takes the FORM value (not the request: do not convert twice); `hasOwnPolicy` keeps a section open while it has values. In the template of the `endpoints` field use `position` (alias of the outer `$index`): inside the inner `@for` of the limits `$index` is the limit, not the endpoint.
- OpenAPI import: `ResourceConfig.importOpenApi` (routes only) shows the "Import OpenAPI" button of `CrudPage`, which opens `OpenApiImportDialog` (`openapi-previews` then `openapi-imports` through `AdminApi.create`; `buildImportRequest` sends only the chosen source). The preview is mandatory before the import button is enabled.
- Dialogs (`shared/modal.ts`): the panel is `max-h-full` and a flex column: title and buttons stay fixed and only the body scrolls (`overflow-y-auto`), so a long form never leaves the screen. Do not put `overflow-y-auto` on the overlay again.
- JWT generator: `core/jwt.ts` (pure, unit tested against the jwt.io reference vector) signs HS256 with Web Crypto (`crypto.subtle`, only in secure contexts: https or localhost); `features/tools/jwt-generator.ts` is the page. The key is only used in the browser: never send it to the API, store it or log it. The key rule is bytes (UTF-8), like the gateway's `HS256_MIN_SECRET_BYTES`; `sub`/`exp`/`iat` cannot be overridden by the additional claims. RS256 cannot be generated here (the private key stays in the security server).
- Version and footer: `core/version.ts` exports `APP_VERSION`, read from `package.json` at build time (`resolveJsonModule`), so the version shown in the footer (`shared/app-footer.ts`, also on the sign in page) is always the one of that file: change it with `npm version <x.y.z> --no-git-tag-version`, never by hand in the code. The footer text is `Gateway • Copyright © <year>`.
- Theme: all colours are CSS variables in `src/styles.css` (`:root` / `.dark`) exposed to Tailwind with `@theme inline` (`bg-surface`, `text-muted`, `border-line`, `bg-primary`...). Components never use `dark:`. `index.html` has an inline script that applies the saved theme before bootstrap.
- Secrets: the JWT key is write only (the API never returns it; `toRequest` sends `null` when left empty = "keep the stored key"); a generated API key is shown once in `SecretDialog`.

- Users: the `users` resource is `adminOnly` (hidden from the navigation of a USER by `Shell` and blocked by `adminGuard` in the route); `FieldDef.editOnly` + `type: 'password'` give it a password on create and an optional new one on edit. The login page has a second form (`changing` signal) that calls `POST /users/change-password` without a session: its 401 must not log out (no stored credentials, so the interceptor ignores it).

## Gotchas

- Two backends: `/api/admin/gateway` (sbj-admin-gateway, numeric ids) and `/api/security` (sbj-gateway-security, OAuth clients identified by `clientId`). Both authenticate the SAME users (table `admin_user`), but `AuthService` keeps two credentials (`authorizationHeader('admin' | 'security')`); `authInterceptor` picks them by URL (`apiOf`). A 401 from the admin API signs out; a 401 from the security API only calls `disconnectSecurity()`, and `CrudPage` then shows `SecurityLogin` again (`needsSecurityLogin`). `login()` silently tries the same credentials on the security API. A `ResourceConfig` for the security API sets `base: SECURITY_API_BASE`; `idOf` gives the row id for the URLs (`byId` for the numeric ones); `rowActions` (`rotate-secret`, `client-keys`) add buttons that `CrudPage#runAction` knows how to run; the `routes` field type is a checkbox list that holds a `string[]`.
- Proxy keys must be `/api/admin/` and `/api/security/` (with the slash; nginx: `location /api/security/` before `location /api/`): `/api` also matches the SPA page `/api-keys` and sends it to the API. Keep `changeOrigin: false` in `proxy.conf.json` (and `Host $http_host` in `nginx.conf`): the admin API rejects (403) a POST whose `Origin` differs from the `Host`, and we rely on same-origin instead of CORS.
- The admin API answers 401 without a `WWW-Authenticate: Basic` challenge on purpose; if it ever sends one, browsers open their native login dialog over the app.
- `noPropertyAccessFromIndexSignature` is on: read index-signature keys with brackets (`value['key']`).
- Signals + OnPush: do not read the DOM right after an action in tests; wait for the response/`whenStable` (the pager label updates before the data arrives).
- The container health check uses `127.0.0.1` because `localhost` resolves to IPv6 inside the nginx image and nginx only listens on IPv4.

## Testing

Unit tests only (`*.spec.ts`: formatting, session/interceptor, theme, resource definitions, overview model, pager). There are no component tests of the pages: check them in a browser (the project was verified with Playwright + Edge against the real stack, in both themes, desktop and mobile).
