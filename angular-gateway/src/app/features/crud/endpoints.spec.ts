import {
  blankEndpoint,
  describePolicy,
  hasOwnPolicy,
  legacyEndpoints,
  normalizePrefix,
  publicPath,
  toEndpointForm,
  toEndpointRequest,
  validateEndpoints,
} from './endpoints';

const blankPolicy = {
  authMode: '',
  replenishRate: '',
  burstCapacity: '',
  identityReplenishRate: '',
  identityBurstCapacity: '',
  dailyQuota: '',
  monthlyQuota: '',
};

describe('endpoints', () => {
  it('normalizes the prefix like the API does', () => {
    expect(normalizePrefix(undefined)).toBe('');
    expect(normalizePrefix('  ')).toBe('');
    expect(normalizePrefix('/')).toBe('');
    expect(normalizePrefix('placeholder')).toBe('/placeholder');
    expect(normalizePrefix(' /team/placeholder// ')).toBe('/team/placeholder');
  });

  it('builds the public path from the prefix and the path of the endpoint', () => {
    expect(publicPath('/placeholder/', ' /posts/** ')).toBe('/placeholder/posts/**');
    expect(publicPath('', '/posts')).toBe('/posts');
    expect(publicPath(null, '/posts')).toBe('/posts');
  });

  it('starts a new endpoint with no path, every method, enabled and the policy of the route', () => {
    expect(blankEndpoint()).toEqual({ path: '', methods: [], enabled: true, ...blankPolicy });
    expect(blankEndpoint()).not.toBe(blankEndpoint());
  });

  it('copies the endpoints of a route without sharing their lists', () => {
    const source = [{ path: '/a', methods: ['GET'], enabled: true }];

    const copy = toEndpointForm(source);

    expect(copy).toEqual([{ path: '/a', methods: ['GET'], enabled: true, ...blankPolicy }]);
    expect(copy[0].methods).not.toBe(source[0].methods);
  });

  it('loads what an endpoint sets for itself as the texts of the form', () => {
    const [form] = toEndpointForm([
      {
        path: '/busy/**',
        methods: [],
        enabled: true,
        authMode: 'NONE',
        limits: {
          replenishRate: 100,
          burstCapacity: 200,
          identityReplenishRate: null,
          identityBurstCapacity: null,
          dailyQuota: 5000,
          monthlyQuota: null,
        },
      },
    ]);

    expect(form).toMatchObject({
      authMode: 'NONE',
      replenishRate: '100',
      burstCapacity: '200',
      identityReplenishRate: '',
      dailyQuota: '5000',
      monthlyQuota: '',
    });
  });

  it('turns the path of a route that has no endpoints into one endpoint per pattern', () => {
    expect(legacyEndpoints(' /a/** , /b/**,, ', ['GET'])).toEqual([
      { path: '/a/**', methods: ['GET'], enabled: true, ...blankPolicy },
      { path: '/b/**', methods: ['GET'], enabled: true, ...blankPolicy },
    ]);
    expect(legacyEndpoints('', [])).toEqual([]);
  });

  it('sends the endpoints trimmed, with nothing set for itself as null', () => {
    expect(
      toEndpointRequest([{ path: ' /a ', methods: ['GET'], enabled: false }, { path: '/b' }]),
    ).toEqual([
      { path: '/a', methods: ['GET'], enabled: false, authMode: null, limits: null },
      { path: '/b', methods: [], enabled: true, authMode: null, limits: null },
    ]);
    expect(toEndpointRequest(null)).toEqual([]);
  });

  it('sends what an endpoint sets for itself as numbers', () => {
    const [request] = toEndpointRequest([
      {
        ...blankEndpoint(),
        path: '/busy/**',
        authMode: 'NONE',
        replenishRate: '100',
        burstCapacity: ' 200 ',
        dailyQuota: '5000',
      },
    ]);

    expect(request.authMode).toBe('NONE');
    expect(request.limits).toEqual({
      replenishRate: 100,
      burstCapacity: 200,
      identityReplenishRate: null,
      identityBurstCapacity: null,
      dailyQuota: 5000,
      monthlyQuota: null,
    });
  });

  it('knows when an endpoint sets something for itself', () => {
    expect(hasOwnPolicy(blankEndpoint())).toBe(false);
    expect(hasOwnPolicy({ ...blankEndpoint(), authMode: 'NONE' })).toBe(true);
    expect(hasOwnPolicy({ ...blankEndpoint(), monthlyQuota: '10' })).toBe(true);
    expect(hasOwnPolicy({ ...blankEndpoint(), monthlyQuota: '  ' })).toBe(false);
  });

  it('describes what an endpoint sets for itself, for the tree', () => {
    expect(describePolicy({ path: '/a', methods: [], enabled: true })).toBe('');
    expect(
      describePolicy({
        path: '/a',
        methods: [],
        enabled: true,
        authMode: 'NONE',
        limits: {
          replenishRate: 100,
          burstCapacity: 200,
          identityReplenishRate: 5,
          identityBurstCapacity: 10,
          dailyQuota: 5000,
          monthlyQuota: 200000,
        },
      }),
    ).toBe(
      'public · 100/s per IP (burst 200) · 5/s per caller (burst 10) · 5,000/day · 200,000/month',
    );
    expect(describePolicy({ path: '/a', methods: [], enabled: true, authMode: 'JWT' })).toBe(
      'auth JWT',
    );
  });

  describe('validation', () => {
    const ok = [{ ...blankEndpoint(), path: '/posts/**', methods: ['GET'] }];

    it('accepts valid endpoints', () => {
      expect(validateEndpoints(ok)).toBeNull();
      expect(
        validateEndpoints([...ok, { ...blankEndpoint(), path: '/posts/**', methods: ['POST'] }]),
      ).toBeNull();
    });

    it('needs at least one endpoint', () => {
      expect(validateEndpoints([])).toContain('at least one');
      expect(validateEndpoints(undefined)).toContain('at least one');
    });

    it('rejects paths that do not start with / or have spaces or commas', () => {
      for (const path of ['', 'posts', '/a b', '/a,/b', ' ']) {
        expect(validateEndpoints([{ ...blankEndpoint(), path }])).toContain('start with /');
      }
    });

    it('rejects the same path with the same methods twice, whatever their order', () => {
      expect(
        validateEndpoints([
          { ...blankEndpoint(), path: '/a', methods: ['GET', 'POST'] },
          { ...blankEndpoint(), path: '/a', methods: ['POST', 'GET'] },
        ]),
      ).toContain('/a is listed twice');
    });

    it('accepts complete limits and quotas on their own', () => {
      const own = { ...blankEndpoint(), path: '/a' };

      expect(
        validateEndpoints([{ ...own, replenishRate: '10', burstCapacity: '20', dailyQuota: '5' }]),
      ).toBeNull();
      expect(
        validateEndpoints([{ ...own, identityReplenishRate: '1', identityBurstCapacity: '2' }]),
      ).toBeNull();
      expect(validateEndpoints([{ ...own, monthlyQuota: '100' }])).toBeNull();
    });

    it('rejects a limit that has only one of its two values', () => {
      const own = { ...blankEndpoint(), path: '/a' };

      expect(validateEndpoints([{ ...own, replenishRate: '10' }])).toContain('per IP');
      expect(validateEndpoints([{ ...own, burstCapacity: '10' }])).toContain('per IP');
      expect(validateEndpoints([{ ...own, identityBurstCapacity: '10' }])).toContain('per caller');
    });

    it('rejects numbers that are not whole and at least 1', () => {
      const own = { ...blankEndpoint(), path: '/a' };

      for (const value of ['0', '-1', '1.5', 'abc']) {
        expect(validateEndpoints([{ ...own, dailyQuota: value }])).toContain('whole numbers');
      }
    });
  });
});
