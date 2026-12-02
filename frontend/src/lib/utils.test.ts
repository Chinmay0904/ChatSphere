import { describe, expect, it } from 'vitest';
import {
  cn,
  formatDayLabel,
  formatRelative,
  initialsOf,
  passwordStrength,
  pluralize,
  sanitizeHandle,
} from '@/lib/utils';

describe('cn', () => {
  it('joins only truthy class names', () => {
    expect(cn('a', false, null, undefined, 'b')).toBe('a b');
  });
});

describe('initialsOf', () => {
  it('handles single and multi-word names', () => {
    expect(initialsOf('Maya Chen')).toBe('MC');
    expect(initialsOf('Chinmay')).toBe('CH');
  });

  it('ignores punctuation and empty input', () => {
    expect(initialsOf('  **Design Guild**  ')).toBe('DG');
    expect(initialsOf('   ')).toBe('?');
  });
});

describe('relative time formatting', () => {
  const now = new Date('2026-01-02T12:00:00.000Z');

  it('formats recent timestamps compactly', () => {
    expect(formatRelative('2026-01-02T11:59:30.000Z', now)).toBe('now');
    expect(formatRelative('2026-01-02T11:58:00.000Z', now)).toBe('2m');
    expect(formatRelative('2026-01-02T11:05:00.000Z', now)).toBe('55m');
    expect(formatRelative('2026-01-01T10:00:00.000Z', now)).toBe('Yesterday');
  });

  it('labels today and yesterday day dividers', () => {
    expect(formatDayLabel('2026-01-02T08:00:00.000Z', now)).toBe('Today');
    expect(formatDayLabel('2026-01-01T08:00:00.000Z', now)).toBe('Yesterday');
  });
});

describe('passwordStrength', () => {
  it('rates common password shapes without throwing', () => {
    expect(passwordStrength('').score).toBe(0);
    expect(passwordStrength('abcdefgh').score).toBeLessThan(passwordStrength('Str0ng!Passphrase').score);
    expect(passwordStrength('Str0ng!Passphrase').label).toBe('Excellent');
  });
});

describe('small helpers', () => {
  it('pluralizes and sanitizes handles', () => {
    expect(pluralize(1, 'message')).toBe('1 message');
    expect(pluralize(2, 'message')).toBe('2 messages');
    expect(sanitizeHandle('Maya_Chen-42')).toBe('maya_chen42');
  });
});
