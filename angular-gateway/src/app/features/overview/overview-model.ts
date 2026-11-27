import { EMPTY, formatDateTime } from '../../core/format';
import {
  ApiKey,
  IpRangeRule,
  RateLimit,
  RequiredHeader,
  Route,
  RouteSecurity,
} from '../../core/models';
import { AUTH_MODE_LABELS } from '../crud/resources';

/** Everything the overview shows, as returned by the API. */
export interface OverviewData {
  routes: Route[];
  securities: RouteSecurity[];
  rateLimits: RateLimit[];
  apiKeys: ApiKey[];
  ipRules: IpRangeRule[];
  headers: RequiredHeader[];
  /** True when a list has more items than were loaded. */
  truncated: boolean;
}

/** A rule of a route, shown as a child row. */
export interface RuleRow {
  key: string;
  type: string;
  /** Resource page where the rule is managed. */
  link: string;
  detail: string;
  active: boolean;
  created: string;
}

/** A route (or the global rules) with its rules. */
export interface RouteGroup {
  key: string;
  name: string;
  subtitle: string;
  /** Requires authentication. */
  secured: boolean;
  /** Group of the rules that apply to every route. */
  global: boolean;
  rules: RuleRow[];
}

/** Key of the group of the global rules. */
export const GLOBAL_GROUP_KEY = '@global';

function securityRow(security: RouteSecurity): RuleRow {
  const jwt = security.jwtAlgorithm ? ` · ${security.jwtAlgorithm}` : '';
  return {
    key: `security-${security.id}`,
    type: 'Security',
    link: '/route-securities',
    detail: `${AUTH_MODE_LABELS[security.authMode]}${jwt}`,
    active: security.active,
    created: formatDateTime(security.creationDatetime),
  };
}

function rateLimitRow(limit: RateLimit): RuleRow {
  return {
    key: `rate-${limit.id}`,
    type: 'Rate limit',
    link: '/rate-limits',
    detail: `${limit.replenishRate} req/s · burst ${limit.burstCapacity}`,
    active: limit.active,
    created: formatDateTime(limit.creationDatetime),
  };
}

function apiKeyRow(key: ApiKey): RuleRow {
  const expires = key.expirationDatetime ? formatDateTime(key.expirationDatetime) : 'never';
  return {
    key: `key-${key.id}`,
    type: 'API key',
    link: '/api-keys',
    detail: `Key #${key.id} · expires ${expires}`,
    active: key.active,
    created: formatDateTime(key.creationDatetime),
  };
}

function ipRuleRow(rule: IpRangeRule): RuleRow {
  return {
    key: `ip-${rule.id}`,
    type: 'IP rule',
    link: '/ip-range-rules',
    detail: `${rule.ruleType} ${rule.cidr}`,
    active: rule.active,
    created: formatDateTime(rule.creationDatetime),
  };
}

function headerRow(header: RequiredHeader): RuleRow {
  return {
    key: `header-${header.id}`,
    type: 'Header',
    link: '/required-headers',
    detail: header.valuePattern
      ? `${header.headerName} matches ${header.valuePattern}`
      : header.headerName,
    active: header.active,
    created: formatDateTime(header.creationDatetime),
  };
}

/** Whether a route requires authentication according to its active security configuration. */
function isSecured(securities: RouteSecurity[], routeName: string): boolean {
  return securities.some(
    (item) => item.routeName === routeName && item.active && item.authMode !== 'NONE',
  );
}

/** Builds the groups of the overview: one per route, plus the global rules (if there are any). */
export function buildGroups(data: OverviewData): RouteGroup[] {
  const groups: RouteGroup[] = data.routes.map((route) => ({
    key: `route-${route.id}`,
    name: route.name,
    subtitle: `${route.path} → ${route.uri}`,
    secured: isSecured(data.securities, route.name),
    global: false,
    rules: [
      ...data.securities.filter((item) => item.routeName === route.name).map(securityRow),
      ...data.rateLimits.filter((item) => item.routeName === route.name).map(rateLimitRow),
      ...data.apiKeys.filter((item) => item.routeName === route.name).map(apiKeyRow),
      ...data.ipRules.filter((item) => item.routeName === route.name).map(ipRuleRow),
      ...data.headers.filter((item) => item.routeName === route.name).map(headerRow),
    ],
  }));

  const globalRules = [
    ...data.ipRules.filter((item) => !item.routeName).map(ipRuleRow),
    ...data.headers.filter((item) => !item.routeName).map(headerRow),
  ];
  if (globalRules.length > 0) {
    groups.push({
      key: GLOBAL_GROUP_KEY,
      name: 'All routes',
      subtitle: 'Global rules',
      secured: false,
      global: true,
      rules: globalRules,
    });
  }
  return groups;
}

/** Filter of the overview tabs. */
export type OverviewFilter = 'all' | 'secured' | 'open';

/** Whether a group matches the selected tab and the search text. */
export function matchesGroup(group: RouteGroup, filter: OverviewFilter, search: string): boolean {
  if (filter === 'secured' && !group.secured) {
    return false;
  }
  if (filter === 'open' && (group.secured || group.global)) {
    return false;
  }
  const term = search.trim().toLowerCase();
  if (!term) {
    return true;
  }
  const haystack = [
    group.name,
    group.subtitle,
    ...group.rules.flatMap((rule) => [rule.type, rule.detail]),
  ];
  return haystack.some((text) => (text || EMPTY).toLowerCase().includes(term));
}
