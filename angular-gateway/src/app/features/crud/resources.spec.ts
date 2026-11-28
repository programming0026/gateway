import { SECURITY_API_BASE } from '../../core/constants';
import { ApiKey, ApiKeyCreated, OAuthClient, RouteSecurity } from '../../core/models';
import { ImportFormValue, buildImportRequest } from './openapi-import-dialog';
import { RESOURCES, RESOURCE_LIST, formatTtl, quotaText, splitList, usesJwt } from './resources';

const blankPolicy = {
  authMode: '',
  replenishRate: '',
  burstCapacity: '',
  identityReplenishRate: '',
  identityBurstCapacity: '',
  dailyQuota: '',
  monthlyQuota: '',
};

describe('resource definitions', () => {
  it('has one definition per administration resource', () => {
    expect(RESOURCE_LIST.map((resource) => resource.key)).toEqual([
      'routes',
      'ip-range-rules',
      'rate-limits',
      'route-securities',
      'api-keys',
      'oauth-clients',
      'required-headers',
      'cors-rules',
      'audit-logs',
      'users',
    ]);
    for (const resource of RESOURCE_LIST) {
      expect(RESOURCES[resource.key]).toBe(resource);
      // The OAuth clients live in another API, at /api/security/clients
      expect(resource.path).toBe(resource.key === 'oauth-clients' ? 'clients' : resource.key);
      expect(resource.columns.length).toBeGreaterThan(0);
    }
  });

  it('offers the users only to administrators, with the password only where it belongs', () => {
    const users = RESOURCES['users'];
    const row = {
      id: 5,
      username: 'maria',
      role: 'USER' as const,
      active: true,
      creationDatetime: null,
      modificationDatetime: null,
    };

    expect(users.adminOnly).toBe(true);
    expect(RESOURCE_LIST.filter((resource) => resource.adminOnly).map((r) => r.key)).toEqual([
      'users',
    ]);
    expect(users.fields.find((f) => f.key === 'password')).toMatchObject({
      type: 'password',
      required: true,
      createOnly: true,
    });
    expect(users.fields.find((f) => f.key === 'newPassword')).toMatchObject({
      type: 'password',
      editOnly: true,
    });
    expect(users.fields.find((f) => f.key === 'newPassword')?.required).toBeFalsy();
    // Nothing of the row but its fields; the stored password never reaches the form
    expect(users.toForm(row)).toEqual({
      username: 'maria',
      password: '',
      newPassword: '',
      role: 'USER',
      active: true,
    });
    expect(users.rowLabel(row)).toBe('maria');
  });

  it('sends the password of a new user, and on edit only a new password or nothing', () => {
    const users = RESOURCES['users'];
    const row = {
      id: 5,
      username: 'maria',
      role: 'USER' as const,
      active: true,
      creationDatetime: null,
      modificationDatetime: null,
    };

    expect(
      users.toRequest(
        { username: ' ana ', password: 'password-1', newPassword: '', role: 'ADMIN', active: true },
        null,
      ),
    ).toEqual({ username: 'ana', password: 'password-1', role: 'ADMIN', active: true });
    expect(
      users.toRequest(
        { username: 'x', password: '', newPassword: '', role: 'USER', active: false },
        row,
      ),
    ).toEqual({ username: 'maria', password: null, role: 'USER', active: false });
    expect(
      users.toRequest(
        {
          username: 'x',
          password: '',
          newPassword: ' reset-password ',
          role: 'USER',
          active: true,
        },
        row,
      ),
    ).toEqual({ username: 'maria', password: 'reset-password', role: 'USER', active: true });
  });

  const routeRow = {
    id: 1,
    name: 'placeholder',
    path: '/placeholder/posts/**,/placeholder/comments/**',
    uri: 'https://jsonplaceholder.typicode.com',
    enabled: true,
    methods: [],
    stripPrefix: 1,
    responseTimeoutMs: 10000,
    retries: 2,
    circuitBreakerEnabled: true,
    prefix: '/placeholder',
    targetPrefix: '',
    endpoints: [
      {
        id: 1,
        path: '/posts/**',
        methods: ['GET', 'POST'],
        enabled: true,
        authMode: null,
        limits: null,
      },
      {
        id: 2,
        path: '/comments/**',
        methods: ['GET'],
        enabled: false,
        authMode: null,
        limits: null,
      },
    ],
    creationDatetime: null,
    modificationDatetime: null,
  };

  it('sends a route as a prefix and endpoints, with the values trimmed', () => {
    const body = RESOURCES['routes'].toRequest(
      {
        name: ' placeholder ',
        prefix: ' placeholder/ ',
        uri: ' https://x.com ',
        endpoints: [
          { path: ' /posts/** ', methods: ['GET', 'POST'], enabled: true },
          { path: '/comments/**', methods: [], enabled: false },
        ],
        stripPrefix: '3',
        responseTimeoutMs: '2500',
        retries: '2',
        circuitBreakerEnabled: true,
        enabled: false,
      },
      null,
    );

    expect(body).toEqual({
      name: 'placeholder',
      prefix: '/placeholder',
      targetPrefix: null,
      uri: 'https://x.com',
      endpoints: [
        {
          path: '/posts/**',
          methods: ['GET', 'POST'],
          enabled: true,
          authMode: null,
          limits: null,
        },
        { path: '/comments/**', methods: [], enabled: false, authMode: null, limits: null },
      ],
      // With a prefix the API works the segments out
      stripPrefix: null,
      responseTimeoutMs: 2500,
      retries: 2,
      circuitBreakerEnabled: true,
      enabled: false,
    });
  });

  it('sends the path to add in front of what is forwarded, normalized, or null when empty', () => {
    const request = (targetPrefix: string) =>
      RESOURCES['routes'].toRequest(
        { name: 'a', prefix: '/a', uri: 'http://a', endpoints: [], targetPrefix },
        null,
      );

    expect(request(' api/ ')).toMatchObject({ targetPrefix: '/api' });
    expect(request('/v1/api')).toMatchObject({ targetPrefix: '/v1/api' });
    expect(request('')).toMatchObject({ targetPrefix: null });
    expect(request('/')).toMatchObject({ targetPrefix: null });
    expect(RESOURCES['routes'].toForm({ ...routeRow, targetPrefix: '/api' })).toMatchObject({
      targetPrefix: '/api',
    });
  });

  it('sends the segments to strip only when there is no prefix', () => {
    const body = RESOURCES['routes'].toRequest(
      { name: 'a', prefix: '', uri: 'http://a', endpoints: [], stripPrefix: '2' },
      null,
    );

    expect(body).toMatchObject({ prefix: null, stripPrefix: 2, enabled: true, retries: 0 });
  });

  it('loads a route into the form without sharing the lists of the row', () => {
    const form = RESOURCES['routes'].toForm(routeRow);

    expect(form).toMatchObject({
      name: 'placeholder',
      prefix: '/placeholder',
      stripPrefix: null,
      retries: 2,
      circuitBreakerEnabled: true,
    });
    expect(form['endpoints']).toEqual([
      { ...blankPolicy, path: '/posts/**', methods: ['GET', 'POST'], enabled: true },
      { ...blankPolicy, path: '/comments/**', methods: ['GET'], enabled: false },
    ]);
    expect((form['endpoints'] as { methods: string[] }[])[0].methods).not.toBe(
      routeRow.endpoints[0].methods,
    );
  });

  it('shows a route that has only a path as endpoints in the form', () => {
    const legacy = {
      ...routeRow,
      prefix: '',
      endpoints: [],
      path: '/a/**,/b/**',
      methods: ['GET'],
      stripPrefix: 1,
    };

    const form = RESOURCES['routes'].toForm(legacy);

    expect(form['endpoints']).toEqual([
      { ...blankPolicy, path: '/a/**', methods: ['GET'], enabled: true },
      { ...blankPolicy, path: '/b/**', methods: ['GET'], enabled: true },
    ]);
    expect(form['stripPrefix']).toBe(1);
  });

  it('lists the endpoints of a route as the lines of its tree', () => {
    expect(RESOURCES['routes'].details?.(routeRow)).toEqual([
      { label: 'GET, POST', text: '/placeholder/posts/**', tone: 'ok', extra: '' },
      { label: 'GET', text: '/placeholder/comments/**', tone: 'off', extra: '' },
    ]);
    expect(
      RESOURCES['routes'].details?.({
        ...routeRow,
        endpoints: [],
        prefix: '',
        path: '/a/**',
        methods: [],
      }),
    ).toEqual([{ label: 'All methods', text: '/a/**', tone: 'ok', extra: '' }]);
    // Only the routes have a tree
    for (const other of RESOURCE_LIST.filter((resource) => resource.key !== 'routes')) {
      expect(other.details).toBeUndefined();
    }
  });

  it('shows in the tree what an endpoint sets for itself', () => {
    const row = {
      ...routeRow,
      endpoints: [
        {
          id: 1,
          path: '/busy/**',
          methods: ['GET'],
          enabled: true,
          authMode: 'NONE' as const,
          limits: {
            replenishRate: 100,
            burstCapacity: 300,
            identityReplenishRate: null,
            identityBurstCapacity: null,
            dailyQuota: null,
            monthlyQuota: null,
          },
        },
      ],
    };

    expect(RESOURCES['routes'].details?.(row)).toEqual([
      {
        label: 'GET',
        text: '/placeholder/busy/**',
        tone: 'ok',
        extra: 'public · 100/s per IP (burst 300)',
      },
    ]);
  });

  it('sends what an endpoint sets for itself and loads it back into the form', () => {
    const endpoint = {
      ...blankPolicy,
      path: '/busy/**',
      methods: ['GET'],
      enabled: true,
      authMode: 'API_KEY',
      replenishRate: '100',
      burstCapacity: '300',
      monthlyQuota: '1000',
    };

    const body = RESOURCES['routes'].toRequest(
      { name: 'a', prefix: '/a', uri: 'http://a', endpoints: [endpoint] },
      null,
    ) as { endpoints: { authMode: string | null; limits: object | null }[] };

    expect(body.endpoints[0].authMode).toBe('API_KEY');
    expect(body.endpoints[0].limits).toMatchObject({
      replenishRate: 100,
      burstCapacity: 300,
      monthlyQuota: 1000,
      dailyQuota: null,
    });
  });

  it('counts the endpoints in the table', () => {
    const column = RESOURCES['routes'].columns.find((item) => item.header === 'Endpoints');

    expect(column?.value(routeRow)).toBe('2 endpoints');
    expect(column?.value({ ...routeRow, endpoints: routeRow.endpoints.slice(0, 1) })).toBe(
      '1 endpoint',
    );
    expect(
      RESOURCES['routes'].columns.find((item) => item.header === 'Prefix')?.value(routeRow),
    ).toBe('/placeholder');
  });

  it('asks for the segments to strip only when the route has no prefix', () => {
    const field = RESOURCES['routes'].fields.find((item) => item.key === 'stripPrefix');

    expect(field?.visibleWhen?.({ prefix: '' })).toBe(true);
    expect(field?.visibleWhen?.({ prefix: '/placeholder' })).toBe(false);
  });

  it('sends a global IP rule with a null route', () => {
    const body = RESOURCES['ip-range-rules'].toRequest(
      { routeName: '', cidr: ' 10.0.0.0/8 ', ruleType: 'DENY', active: true },
      null,
    );

    expect(body).toEqual({ routeName: null, cidr: '10.0.0.0/8', ruleType: 'DENY', active: true });
  });

  it('sends the numbers of a rate limit as numbers', () => {
    const body = RESOURCES['rate-limits'].toRequest(
      { routeName: 'a', replenishRate: '5', burstCapacity: 10, active: false },
      null,
    );

    expect(body).toEqual({
      routeName: 'a',
      replenishRate: 5,
      burstCapacity: 10,
      identityReplenishRate: null,
      identityBurstCapacity: null,
      dailyQuota: null,
      monthlyQuota: null,
      active: false,
    });
  });

  it('sends the per caller limit of a rate limit when it is filled in', () => {
    const body = RESOURCES['rate-limits'].toRequest(
      {
        routeName: 'a',
        replenishRate: 5,
        burstCapacity: 10,
        identityReplenishRate: '50',
        identityBurstCapacity: 100,
        active: true,
      },
      null,
    );

    expect(body).toMatchObject({ identityReplenishRate: 50, identityBurstCapacity: 100 });
  });

  it('describes the per caller limit in the table', () => {
    const column = RESOURCES['rate-limits'].columns.find((item) => item.header === 'Per caller');
    const row = { identityReplenishRate: null, identityBurstCapacity: null };

    expect(column?.value(row)).toBe('No limit');
    expect(column?.value({ identityReplenishRate: 50, identityBurstCapacity: 100 })).toBe(
      '50 / s, burst 100',
    );
  });

  it('knows which authentication modes use JWT', () => {
    expect(usesJwt('JWT')).toBe(true);
    expect(usesJwt('API_KEY_OR_JWT')).toBe(true);
    expect(usesJwt('API_KEY')).toBe(false);
    expect(usesJwt('NONE')).toBe(false);
  });

  it('only sends the JWT settings for the JWT modes', () => {
    const toRequest = RESOURCES['route-securities'].toRequest;

    expect(
      toRequest(
        {
          routeName: 'a',
          authMode: 'API_KEY',
          jwtAlgorithm: 'HS256',
          jwtKey: 'secret',
          active: true,
        },
        null,
      ),
    ).toEqual({
      routeName: 'a',
      authMode: 'API_KEY',
      jwtAlgorithm: null,
      jwtKey: null,
      active: true,
    });
    expect(
      toRequest(
        {
          routeName: 'a',
          authMode: 'JWT',
          jwtAlgorithm: 'HS256',
          jwtKey: ' secret ',
          active: true,
        },
        null,
      ),
    ).toEqual({
      routeName: 'a',
      authMode: 'JWT',
      jwtAlgorithm: 'HS256',
      // sent as typed: a secret may legitimately start or end with spaces
      jwtKey: ' secret ',
      active: true,
    });
  });

  it('leaves the JWT key out when editing without typing a new one (the server keeps the stored key)', () => {
    const row = {
      id: 1,
      routeName: 'a',
      authMode: 'JWT',
      jwtAlgorithm: 'HS256',
      jwtKeyConfigured: true,
      active: true,
    } as RouteSecurity;
    const config = RESOURCES['route-securities'];

    const form = config.toForm(row);
    const body = config.toRequest(form, row) as { jwtKey: string | null };

    expect(form['jwtKey']).toBe('');
    expect(body.jwtKey).toBeNull();
  });

  it('shows the JWT fields only for the JWT modes', () => {
    const fields = RESOURCES['route-securities'].fields;
    const jwtKey = fields.find((field) => field.key === 'jwtKey');

    expect(jwtKey?.visibleWhen?.({ authMode: 'JWT' })).toBe(true);
    expect(jwtKey?.visibleWhen?.({ authMode: 'NONE' })).toBe(false);
  });

  it('builds different bodies to create and to update an API key', () => {
    const config = RESOURCES['api-keys'];
    const value = { routeName: 'a', expirationDatetime: '', active: true };
    const row = { id: 3, routeName: 'a' } as ApiKey;

    expect(config.toRequest(value, null)).toEqual({
      routeName: 'a',
      expirationDatetime: null,
      active: true,
    });
    expect(config.toRequest(value, row)).toEqual({ expirationDatetime: null, active: true });
  });

  it('turns the local expiration into a UTC instant', () => {
    const local = '2030-06-01T10:30';

    const body = RESOURCES['api-keys'].toRequest(
      { routeName: 'a', expirationDatetime: local, active: true },
      null,
    ) as {
      expirationDatetime: string;
    };

    expect(body.expirationDatetime).toBe(new Date(local).toISOString());
  });

  it('exposes the generated API key only from the creation response', () => {
    const secret = RESOURCES['api-keys'].createdSecret?.({
      routeName: 'a',
      apiKey: 'sbj_abc',
    } as ApiKeyCreated);

    expect(secret?.value).toBe('sbj_abc');
    expect(RESOURCES['api-keys'].createdSecret?.({ id: 1 })).toBeNull();
    expect(RESOURCES['routes'].createdSecret).toBeUndefined();
  });

  it('describes the status column of the rules with a tone', () => {
    const column = RESOURCES['rate-limits'].columns.find((item) => item.header === 'Status');

    expect(column?.value({ active: true })).toBe('Active');
    expect(column?.value({ active: false })).toBe('Inactive');
    expect(column?.tone?.({ active: false })).toBe('warn');
  });
});

describe('OAuth clients resource', () => {
  const config = RESOURCES['oauth-clients'];
  const row: OAuthClient = {
    clientId: 'billing',
    clientName: 'Billing',
    routes: ['b', 'a'],
    accessTokenTtlSeconds: 3600,
    active: true,
    creationDatetime: null,
    modificationDatetime: null,
  };

  it('lives in the security API and is identified by its client id', () => {
    expect(config.base).toBe(SECURITY_API_BASE);
    expect(config.idOf(row)).toBe('billing');
    // The rest of the resources are identified by their numeric id and use the administration API
    expect(RESOURCES['routes'].base).toBeUndefined();
    expect(RESOURCES['routes'].idOf({ id: 7 })).toBe(7);
  });

  it('sends the client id only when registering', () => {
    const value = {
      clientId: ' billing ',
      clientName: ' Billing ',
      routes: ['a'],
      accessTokenTtlSeconds: '900',
      active: true,
    };

    expect(config.toRequest(value, null)).toEqual({
      clientId: 'billing',
      clientName: 'Billing',
      routes: ['a'],
      accessTokenTtlSeconds: 900,
      active: true,
    });
    expect(config.toRequest(value, row)).toEqual({
      clientName: 'Billing',
      routes: ['a'],
      accessTokenTtlSeconds: 900,
      active: true,
    });
  });

  it('loads the form with a copy of the routes', () => {
    const form = config.toForm(row);

    expect(form['routes']).toEqual(['b', 'a']);
    expect(form['routes']).not.toBe(row.routes);
  });

  it('validates the client id and the token lifetime in the form', () => {
    const clientId = config.fields.find((field) => field.key === 'clientId');
    const ttl = config.fields.find((field) => field.key === 'accessTokenTtlSeconds');

    expect(clientId?.createOnly).toBe(true);
    expect(new RegExp(clientId?.pattern ?? '').test('billing-service')).toBe(true);
    expect(new RegExp(clientId?.pattern ?? '').test('a b')).toBe(false);
    expect([ttl?.min, ttl?.max]).toEqual([60, 86400]);
  });

  it('shows the secret of a new client and of a rotation once', () => {
    const created = config.createdSecret?.({ client: row, clientSecret: 's3cret' });
    const rotated = config.rotatedSecret?.({ clientId: 'billing', clientSecret: 'n3w' });

    expect(created?.value).toBe('s3cret');
    expect(created?.label).toContain('billing');
    expect(rotated?.value).toBe('n3w');
    expect(config.createdSecret?.({})).toBeNull();
    expect(config.rotatedSecret?.(null)).toBeNull();
  });

  it('offers to see the keys and to rotate the secret of each client', () => {
    expect(config.rowActions?.map((action) => action.id)).toEqual(['client-keys', 'rotate-secret']);
    expect(RESOURCES['routes'].rowActions).toBeUndefined();
  });

  it('describes the lifetime of a token', () => {
    expect(formatTtl(3600)).toBe('1 h');
    expect(formatTtl(7200)).toBe('2 h');
    expect(formatTtl(900)).toBe('15 min');
    expect(formatTtl(90)).toBe('90 s');
  });

  it('lists the routes and the status of a client in its columns', () => {
    const routes = config.columns.find((column) => column.header === 'Routes');
    const status = config.columns.find((column) => column.header === 'Status');

    expect(routes?.value(row)).toBe('b, a');
    expect(status?.value({ ...row, active: false })).toBe('Inactive');
    expect(status?.tone?.({ ...row, active: false })).toBe('warn');
  });
});

describe('audit log resource', () => {
  const config = RESOURCES['audit-logs'];
  const entry = {
    id: 9,
    actor: 'admin',
    action: 'UPDATE' as const,
    resource: 'rate-limits',
    resourceId: '3',
    clientIp: null,
    occurredDatetime: '2026-01-01T10:00:00Z',
  };

  it('is read only, so the page offers no create, edit or delete', () => {
    expect(config.readOnly).toBe(true);
    expect(config.fields).toEqual([]);
    for (const other of RESOURCE_LIST.filter((resource) => resource !== config)) {
      expect(other.readOnly).toBeFalsy();
    }
  });

  it('shows who changed what', () => {
    const cells = config.columns.map((column) => column.value(entry));

    expect(cells).toContain('admin');
    expect(cells).toContain('UPDATE');
    expect(cells).toContain('rate-limits');
    expect(cells).toContain('3');
    expect(config.rowLabel(entry)).toBe('UPDATE rate-limits 3');
  });
});

describe('CORS resource', () => {
  const config = RESOURCES['cors-rules'];

  it('splits origins typed one per line or separated by commas', () => {
    expect(splitList(' https://a.com \n\nhttps://b.com,https://a.com ,')).toEqual([
      'https://a.com',
      'https://b.com',
    ]);
    expect(splitList('')).toEqual([]);
    expect(splitList(null)).toEqual([]);
  });

  it('builds the request from the form', () => {
    const body = config.toRequest(
      {
        routeName: '',
        allowedOrigins: 'https://a.com\nhttps://b.com',
        allowedMethods: ['GET', 'POST'],
        allowedHeaders: 'Authorization, Content-Type',
        exposedHeaders: '',
        allowCredentials: true,
        maxAgeSeconds: '600',
        active: true,
      },
      null,
    );

    expect(body).toEqual({
      routeName: null,
      allowedOrigins: ['https://a.com', 'https://b.com'],
      allowedMethods: ['GET', 'POST'],
      allowedHeaders: ['Authorization', 'Content-Type'],
      exposedHeaders: [],
      allowCredentials: true,
      maxAgeSeconds: 600,
      active: true,
    });
  });

  it('loads a rule into the form as text and describes it in the table', () => {
    const rule = {
      id: 1,
      routeName: null,
      allowedOrigins: ['https://a.com', 'https://b.com'],
      allowedMethods: ['GET'],
      allowedHeaders: ['*'],
      exposedHeaders: [],
      allowCredentials: false,
      maxAgeSeconds: 60,
      active: false,
      creationDatetime: null,
      modificationDatetime: null,
    };
    const form = config.toForm(rule);

    expect(form['allowedOrigins']).toBe('https://a.com\nhttps://b.com');
    expect(form['routeName']).toBe('');
    expect(config.columns.find((column) => column.header === 'Route')?.value(rule)).toBe(
      'All routes',
    );
    expect(config.columns.find((column) => column.header === 'Status')?.value(rule)).toBe(
      'Inactive',
    );
    expect(config.rowLabel(rule)).toBe('all routes: https://a.com, https://b.com');
  });
});

describe('quotas of a rate limit', () => {
  it('are sent as numbers, or null when empty', () => {
    const base = { routeName: 'a', replenishRate: 5, burstCapacity: 10, active: true };

    expect(
      RESOURCES['rate-limits'].toRequest(
        { ...base, dailyQuota: '1000', monthlyQuota: 30000 },
        null,
      ),
    ).toMatchObject({ dailyQuota: 1000, monthlyQuota: 30000 });
    expect(
      RESOURCES['rate-limits'].toRequest({ ...base, dailyQuota: '', monthlyQuota: null }, null),
    ).toMatchObject({ dailyQuota: null, monthlyQuota: null });
  });

  it('are described in the table', () => {
    expect(quotaText(null, null)).toBe('No quota');
    expect(quotaText(1000, null)).toBe('1,000 / day');
    expect(quotaText(null, 200000)).toBe('200,000 / month');
    expect(quotaText(1000, 30000)).toBe('1,000 / day, 30,000 / month');
  });
});

describe('OpenAPI import', () => {
  const base: ImportFormValue = {
    source: 'url',
    url: ' http://orders:8080/v3/api-docs ',
    content: 'ignored',
    routePrefix: ' /orders ',
    mode: 'PER_OPERATION',
    namePrefix: '',
    targetUri: '  ',
    applySecurity: true,
    applyRequiredHeaders: false,
  };

  it('sends only the chosen source and turns empty texts into null', () => {
    expect(buildImportRequest(base)).toEqual({
      url: 'http://orders:8080/v3/api-docs',
      content: null,
      routePrefix: '/orders',
      mode: 'PER_OPERATION',
      namePrefix: null,
      targetUri: null,
      applySecurity: true,
      applyRequiredHeaders: false,
    });
    expect(
      buildImportRequest({ ...base, source: 'content', content: 'openapi: 3.0.0' }),
    ).toMatchObject({
      url: null,
      content: 'openapi: 3.0.0',
    });
  });

  it('is offered on the routes page only', () => {
    expect(RESOURCES['routes'].importOpenApi).toBe(true);
    for (const other of RESOURCE_LIST.filter((resource) => resource.key !== 'routes')) {
      expect(other.importOpenApi).toBeFalsy();
    }
  });

  it('explains the JWT key according to the algorithm', () => {
    const field = RESOURCES['route-securities'].fields.find((f) => f.key === 'jwtKey');

    // RS256 does not take a secret that the user makes up: it needs the public key of the issuer
    expect(field?.hintWhen?.({ jwtAlgorithm: 'RS256' })).toContain('PUBLIC key');
    expect(field?.hintWhen?.({ jwtAlgorithm: 'RS256' })).toContain('public-key.pem');
    expect(field?.placeholderWhen?.({ jwtAlgorithm: 'RS256' })).toContain('BEGIN PUBLIC KEY');
    // HS256 does: a secret of your own
    expect(field?.hintWhen?.({ jwtAlgorithm: 'HS256' })).toContain('at least 32 characters');
    expect(field?.hintWhen?.({ jwtAlgorithm: 'HS256' })).toContain('JWT generator');
    expect(field?.placeholderWhen?.({ jwtAlgorithm: 'HS256' })).toContain('32 characters');
  });

  it('fills the JWT key with the public key of the security server when RS256 is chosen', () => {
    const autoFill = RESOURCES['route-securities'].fields.find((f) => f.key === 'jwtKey')?.autoFill;

    expect(autoFill?.url).toBe('/api/security/public-key.pem');
    expect(autoFill?.when({ authMode: 'JWT', jwtAlgorithm: 'RS256' })).toBe(true);
    expect(autoFill?.when({ authMode: 'API_KEY_OR_JWT', jwtAlgorithm: 'RS256' })).toBe(true);
    // A secret is not a public key: nothing is loaded for HS256, nor when the route does not use JWT
    expect(autoFill?.when({ authMode: 'JWT', jwtAlgorithm: 'HS256' })).toBe(false);
    expect(autoFill?.when({ authMode: 'API_KEY', jwtAlgorithm: 'RS256' })).toBe(false);
  });
});
