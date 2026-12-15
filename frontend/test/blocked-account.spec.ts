import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, useApiErrorText } from '~/composables/useApi';

describe('SRS 3.2.2.5: blocked account message', () => {
  afterEach(() => vi.unstubAllGlobals());

  const text = () => {
    vi.stubGlobal('useI18n', () => ({
      t: (key: string, params?: Record<string, string>) => `${key} ${JSON.stringify(params ?? {})}`,
      te: () => true,
    }));
    return useApiErrorText();
  };

  it('shows the end date of a temporary block', () => {
    const error = new ApiError(403, 'ACCOUNT_BLOCKED', '', {}, { blockedUntil: '2027-01-08T10:00:00.000Z', reason: 'Spam' });
    expect(text()(error)).toBe('errors.ACCOUNT_BLOCKED {"date":"2027-01-08","reason":"Spam"}');
  });

  it('says "permanently" instead of the technical end date of a permanent block', () => {
    const flagged = new ApiError(403, 'ACCOUNT_BLOCKED', '', {}, { blockedUntil: '9999-12-31T00:00:00.000Z', blockedPermanently: true, reason: 'Spam' });
    expect(text()(flagged)).toMatch(/^errors\.ACCOUNT_BLOCKED_FOREVER .*"reason":"Spam"/);
    // an older server without the flag is recognised by the date
    const legacy = new ApiError(403, 'ACCOUNT_BLOCKED', '', {}, { blockedUntil: '9999-12-31T00:00:00.000Z', reason: null });
    expect(text()(legacy)).toMatch(/^errors\.ACCOUNT_BLOCKED_FOREVER /);
  });
});
