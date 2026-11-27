import {
  base64UrlEncode,
  base64UrlEncodeText,
  generateHs256Token,
  isValidHs256Secret,
  lifetimeSeconds,
  parseExtraClaims,
  secretBytes,
  signHs256,
} from './jwt';

describe('jwt', () => {
  it('encodes Base64 URL without padding or unsafe characters', () => {
    // 0xfb 0xff 0xfe is "+//+" in plain Base64
    expect(base64UrlEncode(new Uint8Array([0xfb, 0xff, 0xfe]))).toBe('-__-');
    expect(base64UrlEncodeText('a')).toBe('YQ');
    expect(base64UrlEncodeText('añ')).toBe(
      btoa(String.fromCharCode(0x61, 0xc3, 0xb1)).replace(/=+$/, ''),
    );
  });

  it('signs like the reference example of jwt.io', async () => {
    // https://jwt.io: HS256, key "your-256-bit-secret"
    const token = await signHs256(
      'your-256-bit-secret',
      { alg: 'HS256', typ: 'JWT' },
      { sub: '1234567890', name: 'John Doe', iat: 1516239022 },
    );

    expect(token).toBe(
      'eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.' +
        'eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IkpvaG4gRG9lIiwiaWF0IjoxNTE2MjM5MDIyfQ.' +
        'SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c',
    );
  });

  it('puts the subject, the issue time and the expiration in the token', async () => {
    const now = new Date('2026-01-01T10:00:00Z');

    const generated = await generateHs256Token(
      'k'.repeat(32),
      'maria',
      3600,
      { role: 'reader' },
      now,
    );

    expect(generated.header).toEqual({ alg: 'HS256', typ: 'JWT' });
    expect(generated.payload).toEqual({
      role: 'reader',
      sub: 'maria',
      iat: 1767261600,
      exp: 1767261600 + 3600,
    });
    expect(generated.expiresAt.toISOString()).toBe('2026-01-01T11:00:00.000Z');
    expect(generated.token.split('.')).toHaveLength(3);
    // The token carries what was announced
    const payload = JSON.parse(
      atob(generated.token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')),
    );
    expect(payload.sub).toBe('maria');
    expect(payload.exp).toBe(1767265200);
  });

  it('gives another signature with another key', async () => {
    const a = await generateHs256Token('a'.repeat(32), 'x', 60, {}, new Date(0));
    const b = await generateHs256Token('b'.repeat(32), 'x', 60, {}, new Date(0));

    expect(a.token.split('.').slice(0, 2)).toEqual(b.token.split('.').slice(0, 2));
    expect(a.token.split('.')[2]).not.toBe(b.token.split('.')[2]);
  });

  it('measures the key in bytes, like the gateway does', () => {
    expect(secretBytes('abc')).toBe(3);
    expect(secretBytes('ñ')).toBe(2);
    expect(isValidHs256Secret('a'.repeat(31))).toBe(false);
    expect(isValidHs256Secret('a'.repeat(32))).toBe(true);
    // 16 characters but 32 bytes
    expect(isValidHs256Secret('ñ'.repeat(16))).toBe(true);
  });

  it('turns a lifetime into seconds and refuses the ones that are not valid', () => {
    expect(lifetimeSeconds(15, 'minutes')).toBe(900);
    expect(lifetimeSeconds(1, 'hours')).toBe(3600);
    expect(lifetimeSeconds(7, 'days')).toBe(604800);
    expect(lifetimeSeconds(365, 'days')).toBe(31536000);
    expect(lifetimeSeconds(366, 'days')).toBeNull();
    expect(lifetimeSeconds(0, 'hours')).toBeNull();
    expect(lifetimeSeconds(-1, 'hours')).toBeNull();
    expect(lifetimeSeconds(1.5, 'hours')).toBeNull();
    expect(lifetimeSeconds(Number.NaN, 'hours')).toBeNull();
  });

  it('reads the additional claims', () => {
    expect(parseExtraClaims('')).toEqual({ claims: {} });
    expect(parseExtraClaims('  ')).toEqual({ claims: {} });
    expect(parseExtraClaims('{"role":"reader","n":1}')).toEqual({
      claims: { role: 'reader', n: 1 },
    });
  });

  it('refuses additional claims that are not an object, not JSON, or that override the reserved ones', () => {
    expect(parseExtraClaims('{oops')).toEqual({
      error: 'The additional claims are not valid JSON.',
    });
    expect(parseExtraClaims('[1]')).toMatchObject({
      error: expect.stringContaining('JSON object'),
    });
    expect(parseExtraClaims('"text"')).toMatchObject({
      error: expect.stringContaining('JSON object'),
    });
    expect(parseExtraClaims('null')).toMatchObject({
      error: expect.stringContaining('JSON object'),
    });
    expect(parseExtraClaims('{"exp":1}')).toEqual({
      error: 'exp is set by the form: remove it from the additional claims.',
    });
    expect(parseExtraClaims('{"sub":"x","iat":1}')).toEqual({
      error: 'sub, iat are set by the form: remove them from the additional claims.',
    });
  });
});
