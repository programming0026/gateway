/** Value of one endpoint in the form of a route. Empty texts mean "the same as the route". */
export interface EndpointFormValue {
  path: string;
  methods: string[];
  enabled: boolean;
  /** Own authentication mode, or '' for the one of the route. */
  authMode: string;
  /** Own limits and quotas, or '' for the ones of the route. */
  replenishRate: string;
  burstCapacity: string;
  identityReplenishRate: string;
  identityBurstCapacity: string;
  dailyQuota: string;
  monthlyQuota: string;
}

/** Limits an endpoint sets for itself, as the API sends and receives them. */
export interface EndpointLimits {
  replenishRate: number | null;
  burstCapacity: number | null;
  identityReplenishRate: number | null;
  identityBurstCapacity: number | null;
  dailyQuota: number | null;
  monthlyQuota: number | null;
}

/** Shape the API sends the endpoints of a route in. */
export interface EndpointSource {
  path: string;
  methods: string[];
  enabled: boolean;
  authMode?: string | null;
  limits?: EndpointLimits | null;
}

/** Endpoint as the API receives it. */
export interface EndpointRequest {
  path: string;
  methods: string[];
  enabled: boolean;
  authMode: string | null;
  limits: EndpointLimits | null;
}

/** Names of the numeric settings of an endpoint, in the order the form shows them. */
export const ENDPOINT_NUMBER_FIELDS = [
  'replenishRate',
  'burstCapacity',
  'identityReplenishRate',
  'identityBurstCapacity',
  'dailyQuota',
  'monthlyQuota',
] as const;

/** One numeric setting of an endpoint. */
export type EndpointNumberField = (typeof ENDPOINT_NUMBER_FIELDS)[number];

/** An empty endpoint, to start a new row of the form. */
export const blankEndpoint = (): EndpointFormValue => ({
  path: '',
  methods: [],
  enabled: true,
  authMode: '',
  replenishRate: '',
  burstCapacity: '',
  identityReplenishRate: '',
  identityBurstCapacity: '',
  dailyQuota: '',
  monthlyQuota: '',
});

const PATH_PATTERN = /^\/[^\s,]*$/;

/** Prefix as the API stores it: empty, or starting with a slash and without a trailing one. */
export function normalizePrefix(prefix: unknown): string {
  const text = String(prefix ?? '').trim();
  if (text === '' || text === '/') {
    return '';
  }
  const withSlash = text.startsWith('/') ? text : `/${text}`;
  return withSlash.replace(/\/+$/, '');
}

/** Path the gateway matches: the prefix of the route followed by the path of the endpoint. */
export function publicPath(prefix: unknown, path: string): string {
  return `${normalizePrefix(prefix)}${path.trim()}`;
}

const text = (value: number | null | undefined): string =>
  value === null || value === undefined ? '' : String(value);

/** Copies the endpoints of a route into form values (so the form never shares the lists of the row). */
export function toEndpointForm(endpoints: EndpointSource[]): EndpointFormValue[] {
  return endpoints.map((endpoint) => ({
    path: endpoint.path,
    methods: [...endpoint.methods],
    enabled: endpoint.enabled,
    authMode: endpoint.authMode ?? '',
    replenishRate: text(endpoint.limits?.replenishRate),
    burstCapacity: text(endpoint.limits?.burstCapacity),
    identityReplenishRate: text(endpoint.limits?.identityReplenishRate),
    identityBurstCapacity: text(endpoint.limits?.identityBurstCapacity),
    dailyQuota: text(endpoint.limits?.dailyQuota),
    monthlyQuota: text(endpoint.limits?.monthlyQuota),
  }));
}

/**
 * Endpoints of a route that has only a path: every comma separated pattern with the methods of the
 * route. It is what a route looked like before it had endpoints.
 */
export function legacyEndpoints(path: string, methods: string[]): EndpointFormValue[] {
  return path
    .split(',')
    .map((pattern) => pattern.trim())
    .filter((pattern) => pattern.length > 0)
    .map((pattern) => ({ ...blankEndpoint(), path: pattern, methods: [...methods] }));
}

const numberOrNull = (value: unknown): number | null => {
  const raw = String(value ?? '').trim();
  return raw === '' ? null : Number(raw);
};

/** Endpoints of the form as the API receives them: trimmed, with the limits null when none is set. */
export function toEndpointRequest(value: unknown): EndpointRequest[] {
  if (!Array.isArray(value)) {
    return [];
  }
  return (value as Partial<EndpointFormValue>[]).map((endpoint) => {
    const limits = Object.fromEntries(
      ENDPOINT_NUMBER_FIELDS.map((field) => [field, numberOrNull(endpoint[field])]),
    ) as unknown as EndpointLimits;
    const hasLimits = ENDPOINT_NUMBER_FIELDS.some((field) => limits[field] !== null);
    return {
      path: String(endpoint.path ?? '').trim(),
      methods: [...(endpoint.methods ?? [])],
      enabled: endpoint.enabled !== false,
      authMode: endpoint.authMode ? endpoint.authMode : null,
      limits: hasLimits ? limits : null,
    };
  });
}

/** Tells whether an endpoint sets anything for itself (its own authentication, limits or quotas). */
export function hasOwnPolicy(endpoint: Partial<EndpointFormValue>): boolean {
  return (
    !!endpoint.authMode ||
    ENDPOINT_NUMBER_FIELDS.some((field) => String(endpoint[field] ?? '').trim() !== '')
  );
}

/** Explains why the endpoints of the form are not valid, or returns null when they are. */
export function validateEndpoints(value: unknown): string | null {
  const endpoints = toEndpointRequest(value);
  if (endpoints.length === 0) {
    return 'Add at least one endpoint.';
  }
  const seen = new Set<string>();
  for (const endpoint of endpoints) {
    if (!PATH_PATTERN.test(endpoint.path)) {
      return 'Every path must start with / and contain no spaces or commas.';
    }
    const problem = validateLimits(endpoint);
    if (problem) {
      return problem;
    }
    const key = `${endpoint.path} ${[...endpoint.methods].sort().join(',')}`;
    if (seen.has(key)) {
      return `The path ${endpoint.path} is listed twice with the same methods.`;
    }
    seen.add(key);
  }
  return null;
}

function validateLimits(endpoint: EndpointRequest): string | null {
  const limits = endpoint.limits;
  if (!limits) {
    return null;
  }
  for (const field of ENDPOINT_NUMBER_FIELDS) {
    const number = limits[field];
    if (number !== null && (!Number.isInteger(number) || number < 1)) {
      return `The limits of ${endpoint.path} must be whole numbers of at least 1.`;
    }
  }
  if ((limits.replenishRate === null) !== (limits.burstCapacity === null)) {
    return `${endpoint.path}: set both the requests per second and the burst of the limit per IP, or neither.`;
  }
  if ((limits.identityReplenishRate === null) !== (limits.identityBurstCapacity === null)) {
    return `${endpoint.path}: set both the requests per second and the burst of the limit per caller, or neither.`;
  }
  return null;
}

/** Short text with what an endpoint sets for itself, for the tree of the routes; empty when nothing. */
export function describePolicy(endpoint: EndpointSource): string {
  const parts: string[] = [];
  if (endpoint.authMode) {
    parts.push(endpoint.authMode === 'NONE' ? 'public' : `auth ${endpoint.authMode}`);
  }
  const limits = endpoint.limits;
  if (limits?.replenishRate != null) {
    parts.push(`${limits.replenishRate}/s per IP (burst ${limits.burstCapacity})`);
  }
  if (limits?.identityReplenishRate != null) {
    parts.push(
      `${limits.identityReplenishRate}/s per caller (burst ${limits.identityBurstCapacity})`,
    );
  }
  if (limits?.dailyQuota != null) {
    parts.push(`${limits.dailyQuota.toLocaleString('en-US')}/day`);
  }
  if (limits?.monthlyQuota != null) {
    parts.push(`${limits.monthlyQuota.toLocaleString('en-US')}/month`);
  }
  return parts.join(' · ');
}
