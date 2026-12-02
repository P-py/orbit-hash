/** Primeira espera antes de reconectar. */
export const INITIAL_DELAY_MS = 500;
const MAX_DELAY_MS = 5000;

/** Próxima espera de reconexão: o dobro da anterior, até 5 s (0,5 s, 1 s, 2 s, 4 s, 5 s…). */
export function nextDelay(delay: number): number {
  return Math.min(delay * 2, MAX_DELAY_MS);
}
