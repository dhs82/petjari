import { describe, expect, it } from 'vitest';
import { formatKrw } from './price';

describe('formatKrw', () => {
  it('formats the canonical KRW unit without treating values as ten-thousands of won', () => {
    expect(formatKrw(0)).toBe('0원');
    expect(formatKrw(50000)).toBe('5만원');
    expect(formatKrw(100000000)).toBe('1억원');
    expect(formatKrw(125000000)).toBe('1억 2,500만원');
  });

  it('uses the requested empty label for missing or invalid amounts', () => {
    expect(formatKrw(null)).toBe('-');
    expect(formatKrw('not-a-number', '가격 미정')).toBe('가격 미정');
  });
});
