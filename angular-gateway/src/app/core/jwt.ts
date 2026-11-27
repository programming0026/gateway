import { JWT_HS256_MIN_SECRET_BYTES, JWT_MAX_EXPIRY_DAYS } from './constants';

/** Unit of the lifetime of a token. */
export type ExpiryUnit = 'minutes' | 'hours' | 'days';

/** Seconds in each unit of time. */
const SECONDS_PER_UNIT: Record<ExpiryUnit, number> = { minutes: 60, hours: 3600, days: 86400 };

/** Claims the form decides itself: they cannot be overridden by the additional claims. */
const RESERVED_CLAIMS: readonly string[] = ['sub', 'exp', 'iat'];

/** The signed token and what it carries, to show it. */
export interface GeneratedToken {
  token: string;
  header: Record<string, unknown>;
  payload: Record<string, unknown>;
  /** Moment the token stops being valid. */
  expiresAt: Date;
}

/** Result of reading the additional claims: the claims, or what is wrong with the text. */
export type ExtraClaimsResult = { claims: Record<string, unknown> } | { error: string };

/** Encodes bytes as Base64 URL (no padding), the encoding of the JWT segments. */
export function base64UrlEncode(bytes: Uint8Array): string {
  let binary = '';
  bytes.forEach((byte) => (binary += String.fromCharCode(byte)));
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

/** Encodes a text (UTF-8) as Base64 URL. */
export function base64UrlEncodeText(text: string): string {
  return base64UrlEncode(new TextEncoder().encode(text));
}

/** Size of a key in bytes (UTF-8), which is what the gateway checks: not the number of characters. */
export function secretBytes(secret: string): number {
  return new TextEncoder().encode(secret).length;
}

/** Whether a key is long enough for HS256 (the same rule as the gateway). */
export function isValidHs256Secret(secret: string): boolean {
  return secretBytes(secret) >= JWT_HS256_MIN_SECRET_BYTES;
}

/** Seconds a lifetime lasts, or null when it is not a whole number from 1 to the largest allowed. */
export function lifetimeSeconds(amount: number, unit: ExpiryUnit): number | null {
  if (!Number.isInteger(amount) || amount < 1) {
    return null;
  }
  const seconds = amount * SECONDS_PER_UNIT[unit];
  return seconds <= JWT_MAX_EXPIRY_DAYS * SECONDS_PER_UNIT.days ? seconds : null;
}

/** Reads the optional additional claims: empty is fine, otherwise a JSON object that keeps the reserved claims. */
export function parseExtraClaims(text: string): ExtraClaimsResult {
  if (!text.trim()) {
    return { claims: {} };
  }
  let parsed: unknown;
  try {
    parsed = JSON.parse(text);
  } catch {
    return { error: 'The additional claims are not valid JSON.' };
  }
  if (parsed === null || typeof parsed !== 'object' || Array.isArray(parsed)) {
    return { error: 'The additional claims must be a JSON object, e.g. {"role": "reader"}.' };
  }
  const reserved = Object.keys(parsed).filter((key) => RESERVED_CLAIMS.includes(key));
  if (reserved.length) {
    return {
      error: `${reserved.join(', ')} ${reserved.length > 1 ? 'are' : 'is'} set by the form: remove ${
        reserved.length > 1 ? 'them' : 'it'
      } from the additional claims.`,
    };
  }
  return { claims: parsed as Record<string, unknown> };
}

/** Signs `header.payload` with HMAC SHA-256 and returns the compact token. */
export async function signHs256(
  secret: string,
  header: Record<string, unknown>,
  payload: Record<string, unknown>,
): Promise<string> {
  const signingInput = `${base64UrlEncodeText(JSON.stringify(header))}.${base64UrlEncodeText(
    JSON.stringify(payload),
  )}`;
  const key = await crypto.subtle.importKey(
    'raw',
    new TextEncoder().encode(secret),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    ['sign'],
  );
  const signature = await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(signingInput));
  return `${signingInput}.${base64UrlEncode(new Uint8Array(signature))}`;
}

/**
 * Builds and signs an HS256 token: `sub`, `iat` (now) and `exp` (now + the lifetime), plus the
 * additional claims. The secret is only used here, in the browser.
 */
export async function generateHs256Token(
  secret: string,
  subject: string,
  lifetime: number,
  extraClaims: Record<string, unknown>,
  now: Date = new Date(),
): Promise<GeneratedToken> {
  const issuedAt = Math.floor(now.getTime() / 1000);
  const header = { alg: 'HS256', typ: 'JWT' };
  const payload = { ...extraClaims, sub: subject, iat: issuedAt, exp: issuedAt + lifetime };
  return {
    token: await signHs256(secret, header, payload),
    header,
    payload,
    expiresAt: new Date((issuedAt + lifetime) * 1000),
  };
}
