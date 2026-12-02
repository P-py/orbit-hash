import type { RunState } from '../contract/messages.ts';

/**
 * Texto e ação do botão de pausa para a situação do universo.
 *
 * @param state situação do último quadro; `null` sem quadros recentes.
 * @returns `action` nula quando não há o que fazer (sem workers, benchmark, sem quadros).
 */
export function pauseButtonFor(state: RunState | null): { label: string; action: 'pause' | 'resume' | null } {
  if (state === 'PAUSED') return { label: 'Retomar', action: 'resume' };
  if (state === 'RUNNING') return { label: 'Pausar', action: 'pause' };
  return { label: 'Pausar', action: null };
}

/** Rótulo em português da situação do universo. */
export const RUN_STATE_LABELS: Record<RunState, string> = {
  RUNNING: 'rodando',
  PAUSED: 'pausado',
  WAITING_FOR_WORKERS: 'sem workers',
  BENCHMARKING: 'benchmark',
};
