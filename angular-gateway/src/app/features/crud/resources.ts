import { PUBLIC_KEY_PATH, SECURITY_API_BASE } from '../../core/constants';
import { EMPTY, formatDateTime, toIsoInstant, toLocalInput } from '../../core/format';
import {
  ApiKey,
  ApiKeyCreated,
  AuditLog,
  CorsRule,
  AuthMode,
  IpRangeRule,
  OAuthClient,
  OAuthClientCreated,
  OAuthClientSecret,
  RateLimit,
  ConsoleUser,
  RequiredHeader,
  Route,
  RouteSecurity,
} from '../../core/models';
import {
  describePolicy,
  legacyEndpoints,
  normalizePrefix,
  toEndpointForm,
  toEndpointRequest,
} from './endpoints';
import { FormValue, ResourceConfig, byId } from './resource-config';

/** Trimmed text of a form value, or an empty string. */
const text = (value: FormValue, key: string): string => String(value[key] ?? '').trim();

/** Trimmed text of a form value, or null when it is empty. */
const optionalText = (value: FormValue, key: string): string | null => text(value, key) || null;

/** Whether a mode needs the JWT algorithm and key. */
export const usesJwt = (mode: unknown): boolean => mode === 'JWT' || mode === 'API_KEY_OR_JWT';

/** Human readable name of an authentication mode. */
export const AUTH_MODE_LABELS: Record<AuthMode, string> = {
  NONE: 'No authentication',
  API_KEY: 'API key',
  JWT: 'JWT',
  API_KEY_OR_JWT: 'API key or JWT',
};

/** Splits a list typed as lines or separated by commas, without empty items or repetitions. */
export const splitList = (raw: unknown): string[] => [
  ...new Set(
    String(raw ?? '')
      .split(/[\n,]/)
      .map((item) => item.trim())
      .filter((item) => item.length > 0),
  ),
];

/** Describes the quota of a rate limit in the table. */
export const quotaText = (daily: number | null, monthly: number | null): string => {
  const parts = [
    daily === null ? '' : `${daily.toLocaleString('en-US')} / day`,
    monthly === null ? '' : `${monthly.toLocaleString('en-US')} / month`,
  ].filter((part) => part.length > 0);
  return parts.length > 0 ? parts.join(', ') : 'No quota';
};

const HTTP_METHODS = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'HEAD', 'OPTIONS'];

const optionalNumber = (value: FormValue, key: string): number | null => {
  const raw = value[key];
  return raw === null || raw === undefined || raw === '' ? null : Number(raw);
};

const created = (row: { creationDatetime: string | null }): string =>
  formatDateTime(row.creationDatetime);

const routes: ResourceConfig<Route> = {
  key: 'routes',
  path: 'routes',
  title: 'Routes',
  singular: 'route',
  description:
    'Services exposed through the gateway. Each route has a prefix and the endpoints (paths and methods) ' +
    'it exposes: anything else answers 404. A change is applied by the gateway right away.',
  icon: 'route',
  importOpenApi: true,
  columns: [
    { header: 'Name', value: (row) => row.name },
    { header: 'Prefix', value: (row) => row.prefix || EMPTY, kind: 'mono' },
    {
      header: 'Endpoints',
      value: (row) => {
        const count = row.endpoints.length || row.path.split(',').length;
        return `${count} ${count === 1 ? 'endpoint' : 'endpoints'}`;
      },
    },
    { header: 'Target', value: (row) => row.uri, kind: 'mono' },
    {
      header: 'Status',
      value: (row) => (row.enabled ? 'Enabled' : 'Disabled'),
      kind: 'status',
      tone: (row) => (row.enabled ? 'ok' : 'warn'),
    },
    { header: 'Creation date', value: created },
  ],
  details: (row) =>
    (row.endpoints.length > 0
      ? row.endpoints.map((endpoint) => ({ ...endpoint, path: `${row.prefix}${endpoint.path}` }))
      : legacyEndpoints(row.path, row.methods)
    ).map((endpoint) => ({
      label: endpoint.methods.length > 0 ? endpoint.methods.join(', ') : 'All methods',
      text: endpoint.path,
      tone: endpoint.enabled ? 'ok' : 'off',
      extra: describePolicy(endpoint),
    })),
  fields: [
    {
      key: 'name',
      label: 'Name',
      type: 'text',
      required: true,
      maxLength: 100,
      placeholder: 'project-a',
      hint: 'Unique. The rules of the route (rate limit, security, keys...) refer to this name.',
    },
    {
      key: 'prefix',
      label: 'Prefix',
      type: 'text',
      maxLength: 200,
      placeholder: '/project-a',
      pattern: '^(/?[A-Za-z0-9._~-]+)(/[A-Za-z0-9._~-]+)*/?$|^/?$',
      patternMessage: 'Use letters, digits, dots, dashes and underscores, e.g. /project-a.',
      hint:
        'How the clients reach this service: /project-a/orders. It is removed before calling the ' +
        'service, which receives /orders. Leave it empty to expose the paths as they are.',
    },
    {
      key: 'targetPrefix',
      label: 'Target path prefix',
      type: 'text',
      maxLength: 200,
      placeholder: '/api',
      pattern: '^(/?[A-Za-z0-9._~-]+)(/[A-Za-z0-9._~-]+)*/?$|^/?$',
      patternMessage: 'Use letters, digits, dots, dashes and underscores, e.g. /api.',
      hint:
        'Optional. Added in front of the path sent to the service, after the prefix is removed: ' +
        'with the prefix /jsonmock and /api here, /jsonmock/countries reaches the service as ' +
        '/api/countries.',
    },
    {
      key: 'uri',
      label: 'Target URI',
      type: 'text',
      required: true,
      maxLength: 255,
      placeholder: 'http://project-a:8080',
      hint: 'http, https, ws, wss or lb.',
    },
    {
      key: 'endpoints',
      label: 'Endpoints',
      type: 'endpoints',
      options: HTTP_METHODS.map((method) => ({ value: method, label: method })),
      hint:
        'The paths this route exposes, each with its own methods (none checked = all). Anything not ' +
        'listed answers 404. Paths are Ant style: /posts/** covers /posts and everything below it. ' +
        'An endpoint can have its own authentication, limits and quotas; what it leaves empty uses the ones of the route.',
    },
    {
      key: 'stripPrefix',
      label: 'Path segments to strip',
      type: 'number',
      min: 0,
      max: 10,
      visibleWhen: (value) => normalizePrefix(value['prefix']) === '',
      hint: 'Only without a prefix: leading segments removed before calling the service. Empty = none.',
    },
    {
      key: 'responseTimeoutMs',
      label: 'Response timeout (ms)',
      type: 'number',
      min: 100,
      max: 300000,
      placeholder: 'Gateway default',
      hint: 'How long to wait for the target. Empty = the gateway default.',
    },
    {
      key: 'retries',
      label: 'Retries',
      type: 'number',
      min: 0,
      max: 5,
      defaultValue: 0,
      hint: 'Times a failed GET, HEAD or OPTIONS is retried (502, 503, 504 or connection error). Other methods are never retried.',
    },
    {
      key: 'circuitBreakerEnabled',
      label: 'Circuit breaker',
      type: 'checkbox',
      defaultValue: false,
      hint: 'After too many failures (500, 502, 503, 504, timeouts) the gateway answers 503 at once for a while instead of calling the target.',
    },
    {
      key: 'enabled',
      label: 'Enabled',
      type: 'checkbox',
      defaultValue: true,
      hint: 'A disabled route is not loaded: it answers 404.',
    },
  ],
  toForm: (row) => ({
    name: row.name,
    prefix: row.prefix,
    targetPrefix: row.targetPrefix ?? '',
    uri: row.uri,
    endpoints:
      row.endpoints.length > 0
        ? toEndpointForm(row.endpoints)
        : legacyEndpoints(row.path, row.methods),
    // With a prefix the segments to strip are its segments: the API works them out
    stripPrefix: row.prefix ? null : row.stripPrefix || null,
    responseTimeoutMs: row.responseTimeoutMs,
    retries: row.retries,
    circuitBreakerEnabled: row.circuitBreakerEnabled,
    enabled: row.enabled,
  }),
  toRequest: (value) => {
    const prefix = normalizePrefix(value['prefix']);
    return {
      name: text(value, 'name'),
      prefix: prefix || null,
      targetPrefix: normalizePrefix(value['targetPrefix']) || null,
      uri: text(value, 'uri'),
      endpoints: toEndpointRequest(value['endpoints']),
      stripPrefix: prefix ? null : optionalNumber(value, 'stripPrefix'),
      responseTimeoutMs: optionalNumber(value, 'responseTimeoutMs'),
      retries: Number(value['retries'] ?? 0) || 0,
      circuitBreakerEnabled: value['circuitBreakerEnabled'] === true,
      enabled: value['enabled'] !== false,
    };
  },
  idOf: byId,
  rowLabel: (row) => row.name,
};

const ipRules: ResourceConfig<IpRangeRule> = {
  key: 'ip-range-rules',
  path: 'ip-range-rules',
  title: 'IP rules',
  singular: 'IP rule',
  description:
    'CIDR allow/deny rules. DENY always wins; ALLOW restricts a route to the listed ranges. ' +
    'To block one IP, create a global DENY rule with that IP. A change is applied by the gateway right away.',
  icon: 'globe',
  columns: [
    { header: 'Route', value: (row) => row.routeName ?? 'All routes' },
    { header: 'Range', value: (row) => row.cidr, kind: 'mono' },
    { header: 'Type', value: (row) => row.ruleType },
    {
      header: 'Status',
      value: (row) => (row.active ? 'Active' : 'Inactive'),
      kind: 'status',
      tone: (row) => (row.active ? 'ok' : 'warn'),
    },
    { header: 'Creation date', value: created },
  ],
  fields: [
    {
      key: 'routeName',
      label: 'Route',
      type: 'route',
      allowEmpty: true,
      hint: 'Leave it on "All routes" for a global rule.',
    },
    {
      key: 'cidr',
      label: 'IP address or CIDR range',
      type: 'text',
      required: true,
      maxLength: 50,
      placeholder: '10.0.0.0/8',
      hint: 'IPv4 or IPv6, e.g. 203.0.113.9, 10.0.0.0/8 or 2001:db8::/32.',
    },
    {
      key: 'ruleType',
      label: 'Type',
      type: 'select',
      required: true,
      defaultValue: 'DENY',
      options: [
        { value: 'DENY', label: 'DENY (block)' },
        { value: 'ALLOW', label: 'ALLOW (only these ranges)' },
      ],
    },
    { key: 'active', label: 'Active', type: 'checkbox', defaultValue: true },
  ],
  toForm: (row) => ({
    routeName: row.routeName ?? '',
    cidr: row.cidr,
    ruleType: row.ruleType,
    active: row.active,
  }),
  toRequest: (value) => ({
    routeName: optionalText(value, 'routeName'),
    cidr: text(value, 'cidr'),
    ruleType: value['ruleType'],
    active: value['active'] === true,
  }),
  idOf: byId,
  rowLabel: (row) => `${row.ruleType} ${row.cidr}`,
};

const rateLimits: ResourceConfig<RateLimit> = {
  key: 'rate-limits',
  path: 'rate-limits',
  title: 'Rate limits',
  singular: 'rate limit',
  description:
    'Token bucket applied per client IP to each route, and optionally per authenticated caller (API key or JWT client). ' +
    'Routes without a limit use the gateway default. A change is applied by the gateway right away.',
  icon: 'gauge',
  columns: [
    { header: 'Route', value: (row) => row.routeName },
    { header: 'Requests / second', value: (row) => String(row.replenishRate) },
    { header: 'Burst capacity', value: (row) => String(row.burstCapacity) },
    {
      header: 'Per caller',
      value: (row) =>
        row.identityReplenishRate === null
          ? 'No limit'
          : `${row.identityReplenishRate} / s, burst ${row.identityBurstCapacity}`,
    },
    {
      header: 'Quota',
      value: (row) => quotaText(row.dailyQuota, row.monthlyQuota),
    },
    {
      header: 'Status',
      value: (row) => (row.active ? 'Active' : 'Inactive'),
      kind: 'status',
      tone: (row) => (row.active ? 'ok' : 'warn'),
    },
    { header: 'Creation date', value: created },
  ],
  fields: [
    {
      key: 'routeName',
      label: 'Route',
      type: 'route',
      required: true,
      hint: 'A route can only have one rate limit.',
    },
    {
      key: 'replenishRate',
      label: 'Requests per second',
      type: 'number',
      required: true,
      min: 1,
      defaultValue: 10,
      hint: 'Tokens added to each client bucket every second.',
    },
    {
      key: 'burstCapacity',
      label: 'Burst capacity',
      type: 'number',
      required: true,
      min: 1,
      defaultValue: 20,
      hint: 'Largest burst a client can send.',
    },
    {
      key: 'identityReplenishRate',
      label: 'Per caller: requests per second',
      type: 'number',
      min: 1,
      hint: 'Optional. Limit of each API key or OAuth client, applied after the authentication, so callers behind the same IP (NAT, proxy) do not share a limit. Set it with the burst below, or leave both empty.',
    },
    {
      key: 'identityBurstCapacity',
      label: 'Per caller: burst capacity',
      type: 'number',
      min: 1,
    },
    {
      key: 'dailyQuota',
      label: 'Quota per day',
      type: 'number',
      min: 1,
      hint: 'Optional. Requests each API key or OAuth client may make per UTC day on this route. Unlike the limits above, which smooth the traffic, a quota caps the total. It only applies to authenticated requests.',
    },
    {
      key: 'monthlyQuota',
      label: 'Quota per month',
      type: 'number',
      min: 1,
      hint: 'Optional. Requests per UTC month. When a quota is used up the gateway answers 429 with Retry-After.',
    },
    { key: 'active', label: 'Active', type: 'checkbox', defaultValue: true },
  ],
  toForm: (row) => ({
    routeName: row.routeName,
    replenishRate: row.replenishRate,
    burstCapacity: row.burstCapacity,
    identityReplenishRate: row.identityReplenishRate,
    identityBurstCapacity: row.identityBurstCapacity,
    dailyQuota: row.dailyQuota,
    monthlyQuota: row.monthlyQuota,
    active: row.active,
  }),
  toRequest: (value) => ({
    routeName: text(value, 'routeName'),
    replenishRate: Number(value['replenishRate']),
    burstCapacity: Number(value['burstCapacity']),
    identityReplenishRate: optionalNumber(value, 'identityReplenishRate'),
    identityBurstCapacity: optionalNumber(value, 'identityBurstCapacity'),
    dailyQuota: optionalNumber(value, 'dailyQuota'),
    monthlyQuota: optionalNumber(value, 'monthlyQuota'),
    active: value['active'] === true,
  }),
  idOf: byId,
  rowLabel: (row) => row.routeName,
};

const routeSecurities: ResourceConfig<RouteSecurity> = {
  key: 'route-securities',
  path: 'route-securities',
  title: 'Security',
  singular: 'security configuration',
  description:
    'Authentication required by each route: none, API key, JWT or either. A change is applied by the gateway right away.',
  icon: 'shield',
  columns: [
    { header: 'Route', value: (row) => row.routeName },
    { header: 'Authentication', value: (row) => AUTH_MODE_LABELS[row.authMode] },
    {
      header: 'JWT',
      value: (row) =>
        row.jwtAlgorithm ? `${row.jwtAlgorithm}${row.jwtKeyConfigured ? '' : ' (no key)'}` : EMPTY,
    },
    {
      header: 'Status',
      value: (row) => (row.active ? 'Active' : 'Inactive'),
      kind: 'status',
      tone: (row) => (row.active ? 'ok' : 'warn'),
    },
    { header: 'Creation date', value: created },
  ],
  fields: [
    {
      key: 'routeName',
      label: 'Route',
      type: 'route',
      required: true,
      hint: 'A route can only have one security configuration.',
    },
    {
      key: 'authMode',
      label: 'Authentication',
      type: 'select',
      required: true,
      defaultValue: 'API_KEY',
      options: (Object.keys(AUTH_MODE_LABELS) as AuthMode[]).map((mode) => ({
        value: mode,
        label: AUTH_MODE_LABELS[mode],
      })),
    },
    {
      key: 'jwtAlgorithm',
      label: 'JWT algorithm',
      type: 'select',
      required: true,
      defaultValue: 'HS256',
      visibleWhen: (value) => usesJwt(value['authMode']),
      options: [
        { value: 'HS256', label: 'HS256 (shared secret)' },
        { value: 'RS256', label: 'RS256 (RSA public key)' },
      ],
    },
    {
      key: 'jwtKey',
      label: 'JWT key',
      type: 'textarea',
      maxLength: 8192,
      visibleWhen: (value) => usesJwt(value['authMode']),
      placeholder: 'HS256 secret (32+ characters) or RS256 PEM public key',
      // Creating a configuration with RS256 starts with the public key of the security server, already in the field
      autoFill: {
        url: PUBLIC_KEY_PATH,
        when: (value) => usesJwt(value['authMode']) && value['jwtAlgorithm'] === 'RS256',
        loadedNote:
          'Loaded from the security server (/api/security/public-key.pem). Replace it if the tokens come from another issuer.',
        failedNote:
          'The public key could not be loaded from the security server: paste it by hand.',
      },
      placeholderWhen: (value) =>
        value['jwtAlgorithm'] === 'RS256'
          ? '-----BEGIN PUBLIC KEY-----\n...\n-----END PUBLIC KEY-----'
          : 'A secret of your own, at least 32 characters',
      hint: 'Write only: it is never shown again. When editing, leave it empty to keep the stored key (if the algorithm does not change).',
      hintWhen: (value) =>
        value['jwtAlgorithm'] === 'RS256'
          ? 'Do not make anything up here: paste the RSA PUBLIC key (PEM, 2048 bits or more) of whoever issues the tokens. ' +
            'For the OAuth clients of this platform it is the one of the security server: /api/security/public-key.pem ' +
            'Write only: it is never shown again; when editing, leave it empty to keep the stored key.'
          : 'A secret of your own with at least 32 characters, which you keep: you will sign the tokens with it (page JWT generator). ' +
            'Write only: it is never shown again; when editing, leave it empty to keep the stored key (if the algorithm does not change).',
    },
    { key: 'active', label: 'Active', type: 'checkbox', defaultValue: true },
  ],
  toForm: (row) => ({
    routeName: row.routeName,
    authMode: row.authMode,
    jwtAlgorithm: row.jwtAlgorithm ?? 'HS256',
    jwtKey: '',
    active: row.active,
  }),
  toRequest: (value) => {
    const jwt = usesJwt(value['authMode']);
    return {
      routeName: text(value, 'routeName'),
      authMode: value['authMode'],
      jwtAlgorithm: jwt ? value['jwtAlgorithm'] : null,
      // The key is sent exactly as typed (a secret may start or end with spaces); empty means "keep"
      jwtKey: jwt && String(value['jwtKey'] ?? '').trim() !== '' ? String(value['jwtKey']) : null,
      active: value['active'] === true,
    };
  },
  idOf: byId,
  rowLabel: (row) => row.routeName,
};

const apiKeys: ResourceConfig<ApiKey> = {
  key: 'api-keys',
  path: 'api-keys',
  title: 'API keys',
  singular: 'API key',
  description:
    'Keys that clients send in the X-API-Key header. Each key only works on its route. ' +
    'The key value is shown a single time, when it is generated. Changes apply immediately.',
  icon: 'key',
  columns: [
    { header: 'ID', value: (row) => String(row.id), kind: 'mono' },
    { header: 'Route', value: (row) => row.routeName },
    {
      header: 'Expires',
      value: (row) =>
        formatDateTime(row.expirationDatetime) === EMPTY
          ? 'Never'
          : formatDateTime(row.expirationDatetime),
    },
    {
      header: 'Status',
      value: (row) => (row.active ? 'Active' : 'Inactive'),
      kind: 'status',
      tone: (row) => (row.active ? 'ok' : 'warn'),
    },
    { header: 'Creation date', value: created },
  ],
  fields: [
    {
      key: 'routeName',
      label: 'Route',
      type: 'route',
      required: true,
      createOnly: true,
      hint: 'The key will only be valid on this route.',
    },
    {
      key: 'expirationDatetime',
      label: 'Expiration',
      type: 'datetime',
      hint: 'Optional. Empty means the key never expires. Shown in your local time.',
    },
    { key: 'active', label: 'Active', type: 'checkbox', defaultValue: true },
  ],
  toForm: (row) => ({
    routeName: row.routeName,
    expirationDatetime: toLocalInput(row.expirationDatetime),
    active: row.active,
  }),
  toRequest: (value, row) => {
    const expirationDatetime = toIsoInstant(optionalText(value, 'expirationDatetime'));
    const active = value['active'] === true;
    return row
      ? { expirationDatetime, active }
      : { routeName: text(value, 'routeName'), expirationDatetime, active };
  },
  idOf: byId,
  rowLabel: (row) => `key #${row.id} of ${row.routeName}`,
  createdSecret: (result) => {
    const key = result as ApiKeyCreated;
    return key?.apiKey
      ? {
          title: 'API key generated',
          label: `API key for the route "${key.routeName}"`,
          value: key.apiKey,
          note: 'Copy it now: it is shown only this once and cannot be retrieved later. Clients send it in the X-API-Key header.',
        }
      : null;
  },
};

/** Human readable lifetime of an access token. */
export function formatTtl(seconds: number): string {
  if (seconds % 3600 === 0) {
    return `${seconds / 3600} h`;
  }
  return seconds % 60 === 0 ? `${seconds / 60} min` : `${seconds} s`;
}

const oauthClients: ResourceConfig<OAuthClient> = {
  key: 'oauth-clients',
  path: 'clients',
  base: SECURITY_API_BASE,
  title: 'OAuth clients',
  singular: 'OAuth client',
  description:
    'Applications that ask the security server for access tokens (client_credentials) and generate API keys, ' +
    'each one limited to the routes you choose. The secret is shown a single time, when the client is ' +
    'registered or its secret is rotated. Deactivating a client, or taking a route away from it, also ' +
    'deactivates the API keys that depend on it.',
  icon: 'users',
  columns: [
    { header: 'Client ID', value: (row) => row.clientId, kind: 'mono' },
    { header: 'Name', value: (row) => row.clientName },
    { header: 'Routes', value: (row) => row.routes.join(', ') },
    { header: 'Token lifetime', value: (row) => formatTtl(row.accessTokenTtlSeconds) },
    {
      header: 'Status',
      value: (row) => (row.active ? 'Active' : 'Inactive'),
      kind: 'status',
      tone: (row) => (row.active ? 'ok' : 'warn'),
    },
    { header: 'Creation date', value: created },
  ],
  fields: [
    {
      key: 'clientId',
      label: 'Client ID',
      type: 'text',
      required: true,
      createOnly: true,
      maxLength: 100,
      placeholder: 'billing-service',
      pattern: '^[A-Za-z0-9._-]{3,100}$',
      patternMessage: 'Use 3 to 100 letters, digits, dots, hyphens or underscores.',
      hint: 'Used to request tokens. It cannot be changed later.',
    },
    {
      key: 'clientName',
      label: 'Name',
      type: 'text',
      required: true,
      maxLength: 150,
      placeholder: 'Billing service',
    },
    {
      key: 'routes',
      label: 'Allowed routes',
      type: 'routes',
      required: true,
      hint: 'Its tokens only work on these routes and it can only generate API keys for them.',
    },
    {
      key: 'accessTokenTtlSeconds',
      label: 'Token lifetime (seconds)',
      type: 'number',
      required: true,
      min: 60,
      max: 86400,
      defaultValue: 3600,
      hint: 'Between 60 (1 min) and 86400 (24 h). A token cannot be revoked before it expires.',
    },
    { key: 'active', label: 'Active', type: 'checkbox', defaultValue: true },
  ],
  idOf: (row) => row.clientId,
  toForm: (row) => ({
    clientId: row.clientId,
    clientName: row.clientName,
    routes: [...row.routes],
    accessTokenTtlSeconds: row.accessTokenTtlSeconds,
    active: row.active,
  }),
  toRequest: (value, row) => {
    const common = {
      clientName: text(value, 'clientName'),
      routes: Array.isArray(value['routes']) ? value['routes'] : [],
      accessTokenTtlSeconds: Number(value['accessTokenTtlSeconds']),
      active: value['active'] === true,
    };
    return row ? common : { clientId: text(value, 'clientId'), ...common };
  },
  rowLabel: (row) => row.clientId,
  rowActions: [
    { id: 'client-keys', label: 'API keys of', icon: 'key' },
    { id: 'rotate-secret', label: 'Rotate the secret of', icon: 'refresh' },
  ],
  createdSecret: (result) => {
    const created = result as OAuthClientCreated;
    return created?.clientSecret
      ? {
          title: 'OAuth client registered',
          label: `Secret of the client "${created.client.clientId}"`,
          value: created.clientSecret,
          note:
            'Copy it now: it is shown only this once and cannot be retrieved later. The client sends it with its ' +
            'client id to POST /oauth2/token to get access tokens.',
        }
      : null;
  },
  rotatedSecret: (result) => {
    const rotated = result as OAuthClientSecret;
    return rotated?.clientSecret
      ? {
          title: 'New client secret',
          label: `New secret of the client "${rotated.clientId}"`,
          value: rotated.clientSecret,
          note: 'Copy it now: it is shown only this once. The previous secret stopped working immediately.',
        }
      : null;
  },
};

const requiredHeaders: ResourceConfig<RequiredHeader> = {
  key: 'required-headers',
  path: 'required-headers',
  title: 'Required headers',
  singular: 'required header',
  description:
    'Headers every request must carry, for all routes or for one, with an optional pattern for the value. ' +
    'Requests that miss them get a 400. A change is applied by the gateway right away.',
  icon: 'list',
  columns: [
    { header: 'Route', value: (row) => row.routeName ?? 'All routes' },
    { header: 'Header', value: (row) => row.headerName, kind: 'mono' },
    { header: 'Value pattern', value: (row) => row.valuePattern ?? 'Any value', kind: 'mono' },
    {
      header: 'Status',
      value: (row) => (row.active ? 'Active' : 'Inactive'),
      kind: 'status',
      tone: (row) => (row.active ? 'ok' : 'warn'),
    },
    { header: 'Creation date', value: created },
  ],
  fields: [
    {
      key: 'routeName',
      label: 'Route',
      type: 'route',
      allowEmpty: true,
      hint: 'Leave it on "All routes" for a global rule.',
    },
    {
      key: 'headerName',
      label: 'Header name',
      type: 'text',
      required: true,
      maxLength: 100,
      placeholder: 'X-Tenant-Id',
      hint: 'Letters, digits and hyphens. Not case sensitive.',
    },
    {
      key: 'valuePattern',
      label: 'Value pattern (regex)',
      type: 'text',
      maxLength: 255,
      placeholder: '[a-z0-9-]{3,20}',
      hint: 'Optional. The whole value must match. Empty accepts any non blank value.',
    },
    { key: 'active', label: 'Active', type: 'checkbox', defaultValue: true },
  ],
  toForm: (row) => ({
    routeName: row.routeName ?? '',
    headerName: row.headerName,
    valuePattern: row.valuePattern ?? '',
    active: row.active,
  }),
  toRequest: (value) => ({
    routeName: optionalText(value, 'routeName'),
    headerName: text(value, 'headerName'),
    valuePattern: optionalText(value, 'valuePattern'),
    active: value['active'] === true,
  }),
  idOf: byId,
  rowLabel: (row) => row.headerName,
};

const PASSWORD_RULE = '.{8,72}';
const PASSWORD_RULE_MESSAGE = 'Use between 8 and 72 characters.';

const users: ResourceConfig<ConsoleUser> = {
  key: 'users',
  path: 'users',
  title: 'Users',
  singular: 'user',
  description:
    'The people who can sign in to this console. Administrators also manage the users; the other users ' +
    'manage the gateway only. Only administrators see this page.',
  icon: 'users',
  adminOnly: true,
  columns: [
    { header: 'User', value: (row) => row.username, kind: 'mono' },
    { header: 'Role', value: (row) => (row.role === 'ADMIN' ? 'Administrator' : 'User') },
    {
      header: 'Status',
      value: (row) => (row.active ? 'Active' : 'Inactive'),
      kind: 'status',
      tone: (row) => (row.active ? 'ok' : 'warn'),
    },
    { header: 'Creation date', value: created },
  ],
  fields: [
    {
      key: 'username',
      label: 'User',
      type: 'text',
      required: true,
      createOnly: true,
      maxLength: 100,
      pattern: '[A-Za-z0-9._@-]{3,100}',
      patternMessage: 'Use 3 to 100 letters, digits, dots, underscores, hyphens or @.',
      hint: 'The name used to sign in. It cannot be changed later.',
    },
    {
      key: 'password',
      label: 'Password',
      type: 'password',
      required: true,
      createOnly: true,
      maxLength: 72,
      pattern: PASSWORD_RULE,
      patternMessage: PASSWORD_RULE_MESSAGE,
      hint: '8 to 72 characters. The user can change it from the sign in page.',
    },
    {
      key: 'newPassword',
      label: 'New password',
      type: 'password',
      editOnly: true,
      maxLength: 72,
      pattern: PASSWORD_RULE,
      patternMessage: PASSWORD_RULE_MESSAGE,
      hint: 'Leave it empty to keep the current password.',
    },
    {
      key: 'role',
      label: 'Role',
      type: 'select',
      required: true,
      defaultValue: 'USER',
      options: [
        { value: 'USER', label: 'User (manages the gateway)' },
        { value: 'ADMIN', label: 'Administrator (also manages the users)' },
      ],
      hint: 'There must always be at least one active administrator.',
    },
    {
      key: 'active',
      label: 'Active',
      type: 'checkbox',
      defaultValue: true,
      hint: 'A user that is not active cannot sign in. You cannot deactivate yourself.',
    },
  ],
  toForm: (row) => ({
    username: row.username,
    password: '',
    newPassword: '',
    role: row.role,
    active: row.active,
  }),
  toRequest: (value, row) => ({
    username: row ? row.username : text(value, 'username'),
    // On create the password field is sent; on edit only a new password, and empty keeps the current one
    password: row ? optionalText(value, 'newPassword') : (value['password'] as string),
    role: text(value, 'role'),
    active: value['active'] === true,
  }),
  idOf: byId,
  rowLabel: (row) => row.username,
};

const corsRules: ResourceConfig<CorsRule> = {
  key: 'cors-rules',
  path: 'cors-rules',
  title: 'CORS',
  singular: 'CORS rule',
  description:
    'Which web pages (origins) may call the gateway from a browser. The rule of a route replaces the rule for ' +
    'all routes; routes with neither are not changed. A change is applied by the gateway right away.',
  icon: 'swap',
  columns: [
    { header: 'Route', value: (row) => row.routeName ?? 'All routes' },
    { header: 'Origins', value: (row) => row.allowedOrigins.join(', ') },
    { header: 'Methods', value: (row) => row.allowedMethods.join(', ') },
    { header: 'Credentials', value: (row) => (row.allowCredentials ? 'Yes' : 'No') },
    {
      header: 'Status',
      value: (row) => (row.active ? 'Active' : 'Inactive'),
      kind: 'status',
      tone: (row) => (row.active ? 'ok' : 'warn'),
    },
    { header: 'Creation date', value: created },
  ],
  fields: [
    {
      key: 'routeName',
      label: 'Route',
      type: 'route',
      allowEmpty: true,
      hint: 'Leave it on "All routes" for the rule that applies to every route without its own rule.',
    },
    {
      key: 'allowedOrigins',
      label: 'Allowed origins',
      type: 'textarea',
      required: true,
      placeholder: 'https://app.example.com',
      hint: 'One per line, as scheme://host[:port] with no path. Use * to allow any origin (not with credentials).',
    },
    {
      key: 'allowedMethods',
      label: 'Allowed methods',
      type: 'routes',
      options: HTTP_METHODS.map((method) => ({ value: method, label: method })),
      hint: 'Methods a browser may use. Leave all unchecked for GET, HEAD and POST.',
    },
    {
      key: 'allowedHeaders',
      label: 'Allowed request headers',
      type: 'text',
      placeholder: '*',
      hint: 'Separated by commas, e.g. Authorization, Content-Type. Empty or * = any.',
    },
    {
      key: 'exposedHeaders',
      label: 'Exposed response headers',
      type: 'text',
      placeholder: 'X-Correlation-Id',
      hint: 'Response headers the page may read besides the basic ones.',
    },
    {
      key: 'allowCredentials',
      label: 'Allow credentials',
      type: 'checkbox',
      defaultValue: false,
      hint: 'Lets the page send cookies or the Authorization header. It needs listed origins (no *).',
    },
    {
      key: 'maxAgeSeconds',
      label: 'Preflight cache (seconds)',
      type: 'number',
      min: 0,
      max: 86400,
      defaultValue: 3600,
      hint: 'How long a browser may remember the answer of a preflight request.',
    },
    { key: 'active', label: 'Active', type: 'checkbox', defaultValue: true },
  ],
  toForm: (row) => ({
    routeName: row.routeName ?? '',
    allowedOrigins: row.allowedOrigins.join('\n'),
    allowedMethods: [...row.allowedMethods],
    allowedHeaders: row.allowedHeaders.join(', '),
    exposedHeaders: row.exposedHeaders.join(', '),
    allowCredentials: row.allowCredentials,
    maxAgeSeconds: row.maxAgeSeconds,
    active: row.active,
  }),
  toRequest: (value) => ({
    routeName: optionalText(value, 'routeName'),
    allowedOrigins: splitList(value['allowedOrigins']),
    allowedMethods: Array.isArray(value['allowedMethods']) ? value['allowedMethods'] : [],
    allowedHeaders: splitList(value['allowedHeaders']),
    exposedHeaders: splitList(value['exposedHeaders']),
    allowCredentials: value['allowCredentials'] === true,
    maxAgeSeconds: Number(value['maxAgeSeconds'] ?? 3600),
    active: value['active'] === true,
  }),
  idOf: byId,
  rowLabel: (row) => `${row.routeName ?? 'all routes'}: ${row.allowedOrigins.join(', ')}`,
};

const auditLog: ResourceConfig<AuditLog> = {
  key: 'audit-logs',
  path: 'audit-logs',
  title: 'Audit log',
  singular: 'entry',
  description:
    'Who created, updated or deleted what through the administration API, newest first. ' +
    'The data of the requests is never kept, and entries cannot be changed.',
  icon: 'history',
  readOnly: true,
  columns: [
    { header: 'When', value: (row) => formatDateTime(row.occurredDatetime) },
    { header: 'User', value: (row) => row.actor },
    { header: 'Action', value: (row) => row.action },
    { header: 'Resource', value: (row) => row.resource },
    { header: 'Item', value: (row) => row.resourceId ?? EMPTY, kind: 'mono' },
    { header: 'From', value: (row) => row.clientIp ?? EMPTY, kind: 'mono' },
  ],
  fields: [],
  toForm: () => ({}),
  toRequest: () => ({}),
  idOf: byId,
  rowLabel: (row) => `${row.action} ${row.resource} ${row.resourceId ?? ''}`.trim(),
};

/** Resources managed by the generic CRUD page, indexed by key. */
// The registry mixes resources of different row types, so the row type is erased here.
// eslint-disable-next-line @typescript-eslint/no-explicit-any
export const RESOURCES: Record<string, ResourceConfig<any>> = {
  [routes.key]: routes,
  [ipRules.key]: ipRules,
  [rateLimits.key]: rateLimits,
  [routeSecurities.key]: routeSecurities,
  [apiKeys.key]: apiKeys,
  [oauthClients.key]: oauthClients,
  [requiredHeaders.key]: requiredHeaders,
  [corsRules.key]: corsRules,
  [auditLog.key]: auditLog,
  [users.key]: users,
};

/** Resources in the order they appear in the navigation. */
export const RESOURCE_LIST = [
  routes,
  ipRules,
  rateLimits,
  routeSecurities,
  apiKeys,
  oauthClients,
  requiredHeaders,
  corsRules,
  auditLog,
  users,
];
