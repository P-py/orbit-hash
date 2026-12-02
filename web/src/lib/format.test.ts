import { describe, expect, it } from 'vitest';
import { formatNumber } from './format.ts';

describe('formatNumber', () => {
  it('deve usar vírgula decimal e 4 algarismos significativos', () => {
    expect(formatNumber(39.47841)).toBe('39,48');
  });

  it('deve usar notação científica para valores muito pequenos ou muito grandes', () => {
    expect(formatNumber(0.00012)).toBe('1,20e-4');
    expect(formatNumber(123456)).toBe('1,23e+5');
  });

  it('deve mostrar zero e infinito sem notação científica', () => {
    expect(formatNumber(0)).toBe('0');
    expect(formatNumber(Infinity)).toBe('∞');
  });
});
