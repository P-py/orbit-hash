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
