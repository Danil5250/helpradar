import {
  base32Decode,
  base32Encode,
  decryptSecret,
  encryptSecret,
  hotp,
  otpauthUrl,
  verifyTotp,
} from './two-factor';

// RFC 6238 Appendix B (SHA-1): the shared secret is the ASCII string "12345678901234567890"
const RFC_SECRET = Buffer.from('12345678901234567890', 'ascii');
const at = (seconds: number) => seconds * 1000;
const code6 = (eightDigits: string) => eightDigits.slice(2);

describe('TOTP helpers', () => {
  it('produces the RFC 6238 test values', () => {
    expect(hotp(RFC_SECRET, Math.floor(59 / 30), 8)).toBe('94287082');
    expect(hotp(RFC_SECRET, Math.floor(1111111109 / 30), 8)).toBe('07081804');
    expect(hotp(RFC_SECRET, Math.floor(1234567890 / 30), 8)).toBe('89005924');
    expect(hotp(RFC_SECRET, Math.floor(2000000000 / 30), 8)).toBe('69279037');
  });

  it('encodes the secret as base32 and back', () => {
    expect(base32Encode(RFC_SECRET)).toBe('GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ');
    expect(base32Decode('gezd gnbv-gy3t qojq gezd gnbv gy3t qojq')).toEqual(
      RFC_SECRET,
    );
    expect(() => base32Decode('1!')).toThrow();
  });

  it('accepts the current, previous and next step and nothing older', () => {
    const now = at(1111111109);
    const current = code6('07081804');
    expect(verifyTotp(RFC_SECRET, current, { now })).toBe(37037036);
    expect(verifyTotp(RFC_SECRET, current, { now: now + 30_000 })).toBe(
      37037036,
    );
    expect(verifyTotp(RFC_SECRET, current, { now: now + 90_000 })).toBeNull();
    expect(verifyTotp(RFC_SECRET, '12345', { now })).toBeNull();
    expect(verifyTotp(RFC_SECRET, 'abcdef', { now })).toBeNull();
  });

  it('refuses a code whose step was already used (no replay)', () => {
    const now = at(1111111109);
    expect(
      verifyTotp(RFC_SECRET, code6('07081804'), { now, lastStep: 37037036 }),
    ).toBeNull();
    expect(
      verifyTotp(RFC_SECRET, code6('07081804'), { now, lastStep: 37037035 }),
    ).toBe(37037036);
  });

  it('builds the otpauth link of the authenticator apps', () => {
    const url = otpauthUrl(RFC_SECRET, 'admin');
    expect(url).toMatch(/^otpauth:\/\/totp\/HelpRadar%3Aadmin\?/);
    expect(url).toContain('secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ');
    expect(url).toContain('issuer=HelpRadar');
    expect(url).toContain('digits=6');
  });

  it('keeps the secret encrypted with the server key', () => {
    const stored = encryptSecret(RFC_SECRET, 'server-key');
    expect(stored).not.toContain(base32Encode(RFC_SECRET));
    expect(decryptSecret(stored, 'server-key')).toEqual(RFC_SECRET);
    expect(() => decryptSecret(stored, 'another-key')).toThrow();
    expect(encryptSecret(RFC_SECRET, 'server-key')).not.toBe(stored);
  });
});
