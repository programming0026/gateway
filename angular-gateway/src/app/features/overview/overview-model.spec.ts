import {
  ApiKey,
  IpRangeRule,
  RateLimit,
  RequiredHeader,
  Route,
  RouteSecurity,
} from '../../core/models';
import { GLOBAL_GROUP_KEY, OverviewData, buildGroups, matchesGroup } from './overview-model';

const base = { creationDatetime: '2026-01-01T10:00:00Z', modificationDatetime: null };

const data: OverviewData = {
  routes: [
    {
      id: 1,
      name: 'payments',
      path: '/payments/**',
      uri: 'http://payments:8080',
      ...base,
    } as Route,
    { id: 2, name: 'orders', path: '/orders/**', uri: 'http://orders:8080', ...base } as Route,
  ],
  securities: [
    {
      id: 1,
      routeName: 'payments',
      authMode: 'JWT',
      jwtAlgorithm: 'HS256',
      jwtKeyConfigured: true,
      active: true,
      ...base,
    } as RouteSecurity,
    {
      id: 2,
      routeName: 'orders',
      authMode: 'API_KEY',
      jwtAlgorithm: null,
      jwtKeyConfigured: false,
      active: false,
      ...base,
    } as RouteSecurity,
  ],
  rateLimits: [
    {
      id: 1,
      routeName: 'payments',
      replenishRate: 5,
      burstCapacity: 10,
      active: true,
      ...base,
    } as RateLimit,
  ],
  apiKeys: [
    { id: 7, routeName: 'payments', expirationDatetime: null, active: true, ...base } as ApiKey,
  ],
  ipRules: [
    {
      id: 1,
      routeName: null,
      cidr: '203.0.113.0/24',
      ruleType: 'DENY',
      active: true,
      ...base,
    } as IpRangeRule,
    {
      id: 2,
      routeName: 'payments',
      cidr: '10.0.0.0/8',
      ruleType: 'ALLOW',
      active: true,
      ...base,
    } as IpRangeRule,
  ],
  headers: [
    {
      id: 1,
      routeName: null,
      headerName: 'X-Correlation-Id',
      valuePattern: null,
      active: true,
      ...base,
    } as RequiredHeader,
  ],
  truncated: false,
};

describe('overview model', () => {
  const groups = buildGroups(data);

  it('builds one group per route plus the global rules', () => {
    expect(groups.map((group) => group.name)).toEqual(['payments', 'orders', 'All routes']);
    expect(groups[2].key).toBe(GLOBAL_GROUP_KEY);
    expect(groups[2].global).toBe(true);
  });

  it('puts every rule of a route in its group, in a fixed order', () => {
    expect(groups[0].rules.map((rule) => rule.type)).toEqual([
      'Security',
      'Rate limit',
      'API key',
      'IP rule',
    ]);
    expect(groups[0].rules.map((rule) => rule.detail)).toEqual([
      'JWT · HS256',
      '5 req/s · burst 10',
      'Key #7 · expires never',
      'ALLOW 10.0.0.0/8',
    ]);
  });

  it('keeps the global rules in their own group', () => {
    expect(groups[2].rules.map((rule) => rule.detail)).toEqual([
      'DENY 203.0.113.0/24',
      'X-Correlation-Id',
    ]);
  });

  it('only counts an active security configuration as secured', () => {
    expect(groups[0].secured).toBe(true);
    expect(groups[1].secured).toBe(false); // API_KEY but inactive
  });

  it('omits the global group when there are no global rules', () => {
    const none = buildGroups({ ...data, ipRules: [], headers: [] });

    expect(none.some((group) => group.global)).toBe(false);
  });

  it('filters by the secured/open tabs', () => {
    expect(groups.filter((group) => matchesGroup(group, 'secured', '')).map((g) => g.name)).toEqual(
      ['payments'],
    );
    expect(groups.filter((group) => matchesGroup(group, 'open', '')).map((g) => g.name)).toEqual([
      'orders',
    ]);
    expect(groups.filter((group) => matchesGroup(group, 'all', '')).length).toBe(3);
  });

  it('searches in the route data and in its rules', () => {
    expect(
      groups.filter((group) => matchesGroup(group, 'all', 'ORDERS')).map((g) => g.name),
    ).toEqual(['orders']);
    expect(
      groups.filter((group) => matchesGroup(group, 'all', '10.0.0.0')).map((g) => g.name),
    ).toEqual(['payments']);
    expect(groups.filter((group) => matchesGroup(group, 'all', 'nothing like this')).length).toBe(
      0,
    );
  });
});
