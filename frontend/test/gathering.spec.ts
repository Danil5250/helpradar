import { describe, expect, it } from 'vitest';
import { formatMoney, fundedPercent, jarLabel, progressPercent, progressState } from '../utils/gathering';
import { normalizeJarUrl, validateGathering, type GatheringFormValues } from '../utils/validation';

const form: GatheringFormValues = {
  title: 'Генератор',
  description: 'Генератор для лікарні.',
  whoNeedsHelp: 'Лікарня',
  whereSpent: 'Генератор',
  categoryId: 2,
  goal: 45000,
  collected: 0,
  jarUrl: 'send.monobank.ua/jar/3wR9tL5bYz',
  isUrgent: false,
};

describe('gatherings', () => {
  it('accepts a complete form', () => {
    expect(validateGathering(form)).toEqual({});
    expect(validateGathering({ ...form, collected: '' })).toEqual({});
  });

  it('reports every wrong field', () => {
    const errors = validateGathering({
      title: ' ab ',
      description: 'short',
      whoNeedsHelp: ' ',
      whereSpent: '',
      categoryId: null,
      goal: '',
      collected: -1,
      jarUrl: 'https://evil.test/jar/3wR9tL5bYz',
      isUrgent: false,
    });
    expect(Object.keys(errors).sort()).toEqual(['categoryId', 'collected', 'description', 'goal', 'jarUrl', 'title', 'whereSpent', 'whoNeedsHelp']);
    for (const goal of [0, 1.5, 100_000_001]) expect(validateGathering({ ...form, goal }).goal).toBe('GOAL_INVALID');
  });

  it('asks for 5 to 225 characters about who is helped and where the money goes (SRS 3.2.25)', () => {
    expect(validateGathering({ ...form, whoNeedsHelp: 'Мамі', whereSpent: 'Ліки' })).toEqual({
      whoNeedsHelp: 'WHO_NEEDS_HELP_INVALID',
      whereSpent: 'WHERE_SPENT_INVALID',
    });
    expect(validateGathering({ ...form, whoNeedsHelp: 'Мамі.', whereSpent: 'x'.repeat(225) })).toEqual({});
  });

  it('accepts a period of 1 to 30 whole days on creation', () => {
    for (const durationDays of [1, 30]) expect(validateGathering({ ...form, durationDays })).toEqual({});
    for (const durationDays of [0, 31, 2.5, '' as const]) expect(validateGathering({ ...form, durationDays }).durationDays).toBe('DURATION_INVALID');
  });

  it('brings the jar link to one form', () => {
    const url = 'https://send.monobank.ua/jar/3wR9tL5bYz';
    for (const value of [
      'send.monobank.ua/jar/3wR9tL5bYz',
      'http://send.monobank.ua/jar/3wR9tL5bYz/',
      ` ${url} `,
      `${url}?utm=1`,
      `${url}/?utm=1`,
      `${url}/#top?utm=1`,
    ])
      expect(normalizeJarUrl(value)).toBe(url);
    expect(normalizeJarUrl('  ')).toBe('');
    expect(validateGathering({ ...form, jarUrl: 'send.monobank.ua.evil.test/jar/3wR9tL5bYz' }).jarUrl).toBe('JAR_URL_INVALID');
    expect(validateGathering({ ...form, jarUrl: `${url}?utm=1\ninvalid` }).jarUrl).toBe('JAR_URL_INVALID');
    expect(jarLabel(url)).toBe('send.monobank.ua/jar/3wR9tL5bYz');
  });

  it('shows money and progress', () => {
    expect(formatMoney(38400).replace(/\s/g, ' ')).toBe('38 400 ₴');
    expect(progressPercent(38400, 45000)).toBe(85);
    expect(progressPercent(44999, 45000)).toBe(99);
    expect(progressPercent(90000, 45000)).toBe(100);
    expect(progressPercent(0, 0)).toBe(0);
  });

  it('colours the bar by progress, not by urgency, and keeps the real share past the goal', () => {
    expect(fundedPercent(1750, 1000)).toBe(175);
    expect(fundedPercent(999, 1000)).toBe(99);
    expect(fundedPercent(10, 0)).toBe(0);
    expect(progressState(999, 1000, 'Active')).toBe('collecting');
    expect(progressState(1000, 1000, 'Active')).toBe('reached');
    expect(progressState(1750, 1000, 'Active')).toBe('reached');
    expect(progressState(90000, 119936, 'Closed')).toBe('closed');
    expect(progressState(1750, 1000, 'Closed')).toBe('closed');
  });
});
