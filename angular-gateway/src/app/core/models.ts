/** Authentication required by a route. */
export type AuthMode = 'NONE' | 'API_KEY' | 'JWT' | 'API_KEY_OR_JWT';

/** JWT signature algorithm. */
export type JwtAlgorithm = 'HS256' | 'RS256';

/** Type of an IP range rule. */
export type IpRuleType = 'ALLOW' | 'DENY';

/** A page of results. */
export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** Fields shared by every resource returned by the API. */
export interface Entity {
  id: number;
  creationDatetime: string | null;
  modificationDatetime: string | null;
}

/** A path a route exposes, with the methods it accepts. */
export interface RouteEndpoint {
  id: number;
  path: string;
  methods: string[];
  enabled: boolean;
  /** Own authentication mode; null = the one of the route. */
  authMode: AuthMode | null;
  /** Own limits and quotas; null = the ones of the route. */
  limits: {
    replenishRate: number | null;
    burstCapacity: number | null;
    identityReplenishRate: number | null;
    identityBurstCapacity: number | null;
    dailyQuota: number | null;
    monthlyQuota: number | null;
  } | null;
}

export interface Route extends Entity {
  name: string;
  path: string;
  uri: string;
  enabled: boolean;
  methods: string[];
  stripPrefix: number;
  responseTimeoutMs: number | null;
  retries: number;
  circuitBreakerEnabled: boolean;
  prefix: string;
  targetPrefix: string;
  endpoints: RouteEndpoint[];
}

export interface CorsRule extends Entity {
  routeName: string | null;
  allowedOrigins: string[];
  allowedMethods: string[];
  allowedHeaders: string[];
  exposedHeaders: string[];
  allowCredentials: boolean;
  maxAgeSeconds: number;
  active: boolean;
}

export type OpenApiImportMode = 'ENDPOINTS' | 'PER_API' | 'PER_OPERATION';

/** Body of the preview and of the import of an OpenAPI document. */
export interface OpenApiImportRequest {
  url: string | null;
  content: string | null;
  routePrefix: string | null;
  mode: OpenApiImportMode;
  namePrefix: string | null;
  targetUri: string | null;
  applySecurity: boolean;
  applyRequiredHeaders: boolean;
}

/** A route an import would create. */
export interface OpenApiRouteItem {
  name: string;
  path: string;
  uri: string;
  methods: string[];
  stripPrefix: number;
  enabled: boolean;
  authMode: AuthMode | null;
  requiredHeaders: string[];
  status: 'NEW' | 'EXISTING';
  notes: string[];
  prefix: string;
  endpoints: {
    path: string;
    methods: string[];
    enabled: boolean;
    authMode: AuthMode | null;
  }[];
}

/** What an import would do. */
export interface OpenApiPlan {
  title: string;
  version: string | null;
  items: OpenApiRouteItem[];
  warnings: string[];
  newCount: number;
  skippedCount: number;
}

/** What an import did. */
export interface OpenApiImportResult {
  createdRoutes: string[];
  skippedRoutes: string[];
  securitiesCreated: number;
  headersCreated: number;
  warnings: string[];
}

/** An entry of the audit log (read only). */
export interface AuditLog {
  id: number;
  actor: string;
  action: 'CREATE' | 'UPDATE' | 'DELETE';
  resource: string;
  resourceId: string | null;
  clientIp: string | null;
  occurredDatetime: string;
}

export interface IpRangeRule extends Entity {
  routeName: string | null;
  cidr: string;
  ruleType: IpRuleType;
  active: boolean;
}

export interface RateLimit extends Entity {
  routeName: string;
  replenishRate: number;
  burstCapacity: number;
  identityReplenishRate: number | null;
  identityBurstCapacity: number | null;
  dailyQuota: number | null;
  monthlyQuota: number | null;
  active: boolean;
}

export interface RouteSecurity extends Entity {
  routeName: string;
  authMode: AuthMode;
  jwtAlgorithm: JwtAlgorithm | null;
  jwtKeyConfigured: boolean;
  active: boolean;
}

export interface ApiKey extends Entity {
  routeName: string;
  expirationDatetime: string | null;
  active: boolean;
}

/** Response of the creation of an API key: the only one that contains the key value. */
export interface ApiKeyCreated {
  id: number;
  routeName: string;
  apiKey: string;
  expirationDatetime: string | null;
  active: boolean;
  creationDatetime: string | null;
}

/** Role of a user of the console: ADMIN also manages the users. */
export type UserRole = 'ADMIN' | 'USER';

/** A user of the console (the password is never returned). */
export interface ConsoleUser extends Entity {
  username: string;
  role: UserRole;
  active: boolean;
}

/** The signed in user. */
export interface CurrentUser {
  username: string;
  role: UserRole;
}

export interface RequiredHeader extends Entity {
  routeName: string | null;
  headerName: string;
  valuePattern: string | null;
  active: boolean;
}

/** Validation error of one field. */
export interface FieldError {
  field: string;
  message: string;
}

/** Error body returned by the API. */
export interface ErrorResponse {
  timestamp?: string;
  status: number;
  error?: string;
  message: string;
  path?: string;
  errors?: FieldError[];
}

/** An OAuth2 client of the security API. It is identified by its client id, not by a number. */
export interface OAuthClient {
  clientId: string;
  clientName: string;
  routes: string[];
  accessTokenTtlSeconds: number;
  active: boolean;
  creationDatetime: string | null;
  modificationDatetime: string | null;
}

/** Response of the registration of an OAuth2 client: the only one (with the rotation) that has the secret. */
export interface OAuthClientCreated {
  client: OAuthClient;
  clientSecret: string;
}

/** Response of the rotation of the secret of an OAuth2 client. */
export interface OAuthClientSecret {
  clientId: string;
  clientSecret: string;
}
