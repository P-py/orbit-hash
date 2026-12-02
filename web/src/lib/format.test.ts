import { describe, expect, it } from 'vitest';
import { unitsFor } from './body-info.ts';
import { formatNumber, formatRate, formatSimTime } from './format.ts';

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

describe('tempo e ritmo', () => {
  it('deve usar a unidade de tempo do cenário quando ela existe', () => {
    expect(formatSimTime(58.4166, unitsFor('sistema-solar'))).toBe('58,42 anos');
    expect(formatRate(0.98, unitsFor('vazio'))).toBe('0,98 anos/s');
  });

  it('deve mostrar só os números nas unidades do próprio cenário', () => {
    expect(formatSimTime(3, unitsFor('figura-oito'))).toBe('3,00');
    expect(formatRate(1.5, unitsFor('figura-oito'))).toBe('1,5 por segundo');
  });
});
