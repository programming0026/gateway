/** Base path of the administration API (proxied to sbj-admin-gateway, see proxy.conf.json and nginx.conf). */
export const API_BASE = '/api/admin/gateway';

/** Base path of the security API (proxied to sbj-gateway-security): OAuth2 clients and their API keys. */
export const SECURITY_API_BASE = '/api/security';

/** Public key of the security server (RS256, PEM): it is public, so it is requested without credentials. */
export const PUBLIC_KEY_PATH = `${SECURITY_API_BASE}/public-key.pem`;

/** Browser storage keys. */
export const STORAGE_KEYS = {
  /** Basic credentials of the administration API (sessionStorage: cleared when the tab is closed). */
  auth: 'gateway-auth',
  /** Name of the signed in administrator (sessionStorage). */
  user: 'gateway-user',
  /** Basic credentials of the security API (sessionStorage). It has its own administrator. */
  securityAuth: 'gateway-security-auth',
  /** Role of the signed in user, ADMIN or USER (sessionStorage). */
  role: 'gateway-role',
  /** Selected theme (localStorage). */
  theme: 'gateway-theme',
} as const;

/** Page sizes offered by the pager. */
export const PAGE_SIZES: readonly number[] = [5, 10, 20, 50, 100];

/** Default page size. */
export const DEFAULT_PAGE_SIZE = 10;

/** Largest page size accepted by the API. */
export const MAX_PAGE_SIZE = 100;

/** Milliseconds a toast stays on screen. */
export const TOAST_DURATION_MS = 4500;

/** Shortest HS256 key in bytes: the same rule as the gateway (RFC 7518, the key is as long as the hash). */
export const JWT_HS256_MIN_SECRET_BYTES = 32;

/** Longest lifetime the token generator offers, in days. */
export const JWT_MAX_EXPIRY_DAYS = 365;
