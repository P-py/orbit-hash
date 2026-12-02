import type { Units } from './body-info.ts';

const decimal = new Intl.NumberFormat('pt-BR', { maximumSignificantDigits: 4 });

/**
 * Número com 4 algarismos significativos em português; notação científica para valores muito pequenos
 * ou muito grandes.
 */
export function formatNumber(value: number): string {
  if (!Number.isFinite(value)) return '∞';
  const magnitude = Math.abs(value);
  if (magnitude !== 0 && (magnitude < 1e-3 || magnitude >= 1e5)) return value.toExponential(2).replace('.', ',');
  return decimal.format(value);
}

const twoDecimals = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

/** Tempo simulado com duas casas e a unidade do cenário ("58,42 anos"); sem unidade, só o número. */
export function formatSimTime(simTime: number, units: Units): string {
  return `${twoDecimals.format(simTime)}${units.time}`;
}

/** Ritmo da simulação ("0,98 anos/s"); sem unidade de tempo, "0,98 por segundo". */
export function formatRate(rate: number, units: Units): string {
  return units.time ? `${formatNumber(rate)}${units.time}/s` : `${formatNumber(rate)} por segundo`;
}
