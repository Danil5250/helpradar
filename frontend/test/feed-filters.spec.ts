import { computed, effectScope, nextTick, ref, watch } from 'vue';
import { useFeedFilters } from '~/composables/useFeedFilters';
import { describe, expect, it, vi } from 'vitest';
import { emptyFilters, feedQuery, filterError, highlightParts } from '~/utils/feedFilters';

describe('SRS 3.2.8–3.2.9', () => {
  it('combines categories with the remaining criteria and clears all parameters on reset', () => {
    expect(feedQuery({ ...emptyFilters('helpOffer'), q: '  Вода  ', categories: [2, 5], urgent: true, status: 'Active' })).toEqual({
      q: 'Вода',
      type: 'helpOffer',
      categoryIds: '2,5',
      urgentOnly: true,
      status: 'Active',
    });
    expect(feedQuery(emptyFilters())).toEqual({});
  });
  it('uses Kyiv calendar days across midnight and the daylight saving transition', () => {
    const now = new Date('2026-03-29T21:05:00Z');
    expect(feedQuery({ ...emptyFilters(), period: '3' }, now)).toEqual({ dateFrom: '2026-03-28', dateTo: '2026-03-30' });
    expect(feedQuery({ ...emptyFilters(), period: '1' }, now)).toEqual({ dateFrom: '2026-03-30', dateTo: '2026-03-30' });
  });
  it('validates a trimmed query and date range', () => {
    expect(filterError({ ...emptyFilters(), q: ' і ' })).toBe('search.short');
    expect(filterError({ ...emptyFilters(), period: 'custom', from: '2026-02-02', to: '2026-02-01' })).toBe('search.range');
  });
  it('highlights whole words with equivalent apostrophes without generating HTML', () => {
    const text = '<b>Сім’ї</b> потрібна вода, водами';
    const parts = highlightParts(text, "вода СІМ'Ї");
    expect(parts.filter((p) => p.match).map((p) => p.text)).toEqual(['Сім’ї', 'вода']);
    expect(parts.map((p) => p.text).join('')).toBe(text);
  });
});

it('debounces keyword changes, restores filters and cancels pending searches on reset', async () => {
  const scope = effectScope();
  const saved = new Map<string, string>();
  vi.useFakeTimers();
  vi.stubGlobal('useAuth', () => ({ user: ref(null) }));
  vi.stubGlobal('useI18n', () => ({ t: (key: string) => key }));
  vi.stubGlobal('sessionStorage', { getItem: (key: string) => saved.get(key), setItem: (key: string, value: string) => saved.set(key, value) });
  vi.stubGlobal('computed', computed);
  vi.stubGlobal('ref', ref);
  vi.stubGlobal('watch', watch);
  try {
    const { selection, filters } = scope.run(() => useFeedFilters('test'))!;
    selection.value.q = 'в';
    await nextTick();
    await vi.advanceTimersByTimeAsync(500);
    expect(filters.value).toEqual({});
    selection.value.q = 'во';
    await nextTick();
    await vi.advanceTimersByTimeAsync(200);
    selection.value.q = 'вода';
    selection.value.categories = [2, 3];
    await nextTick();
    await vi.advanceTimersByTimeAsync(299);
    expect(filters.value).toEqual({});
    await vi.advanceTimersByTimeAsync(1);
    expect(filters.value).toEqual({ q: 'вода', categoryIds: '2,3' });
    expect(scope.run(() => useFeedFilters('test'))!.filters.value).toEqual(filters.value);
    selection.value.q = 'нове';
    await nextTick();
    selection.value = emptyFilters();
    await nextTick();
    await vi.advanceTimersByTimeAsync(300);
    expect(filters.value).toEqual({});
  } finally {
    scope.stop();
    vi.useRealTimers();
    vi.unstubAllGlobals();
  }
});
