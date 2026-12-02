import type { ClusterView, RingPoint, WorkerView } from '../contract/messages.ts';

/** Tempo que o cartão de um worker que saiu continua visível, em cinza, com o motivo. */
export const DEPARTED_VISIBLE_MS = 3000;

/** Worker que saiu do anel, com o motivo já traduzido e o instante em que a saída chegou. */
export interface Departure {
  worker: WorkerView;
  reason: string;
  at: number;
}

/**
 * Estado do painel do cluster.
 *
 * @property lastSeen último dado conhecido de cada worker, para montar o cartão de quem saiu mesmo que a
 *   visão sem ele chegue antes do evento de saída.
 */
export interface ClusterState {
  workers: WorkerView[];
  ring: RingPoint[];
  virtualNodesPerWorker: number;
  departures: Departure[];
  lastSeen: Record<string, WorkerView>;
}

/** Painel sem nenhuma visão recebida. */
export function emptyCluster(): ClusterState {
  return { workers: [], ring: [], virtualNodesPerWorker: 0, departures: [], lastSeen: {} };
}

/** Aplica uma visão nova; um worker que voltou ao anel deixa de aparecer como saído. */
export function applyView(state: ClusterState, view: ClusterView, now: number): ClusterState {
  const present = new Set(view.workers.map((worker) => worker.workerId));
  const lastSeen = { ...state.lastSeen };
  for (const worker of view.workers) lastSeen[worker.workerId] = worker;
  return {
    workers: view.workers,
    ring: view.ring,
    virtualNodesPerWorker: view.virtualNodesPerWorker,
    departures: visibleDepartures(state, now).filter((departure) => !present.has(departure.worker.workerId)),
    lastSeen,
  };
}

/** Registra a saída de um worker (evento `cluster.worker-left`) com o motivo recebido. */
export function recordDeparture(state: ClusterState, workerId: string, reason: string, now: number): ClusterState {
  const known = state.lastSeen[workerId] ?? {
    workerId,
    address: '',
    status: 'DEAD',
    assignedBodies: 0,
    lastComputeMs: 0,
    artificialDelayMs: 0,
    colorIndex: -1,
  };
  const departure = { worker: { ...known, status: 'DEAD' as const }, reason: departureReason(reason), at: now };
  return {
    ...state,
    workers: state.workers.filter((worker) => worker.workerId !== workerId),
    departures: [...state.departures.filter((item) => item.worker.workerId !== workerId), departure],
  };
}

/** Saídas ainda visíveis em [now]. */
export function visibleDepartures(state: ClusterState, now: number): Departure[] {
  return state.departures.filter((departure) => now - departure.at < DEPARTED_VISIBLE_MS);
}

/**
 * Motivo de saída em português: os códigos gRPC das falhas de cálculo viram frases curtas; os demais
 * motivos ("heartbeat expirado", "desligamento") já chegam em português.
 */
export function departureReason(reason: string): string {
  if (reason.includes('DEADLINE_EXCEEDED')) return 'prazo de cálculo estourado';
  if (reason.includes('UNAVAILABLE')) return 'sem conexão';
  return reason;
}

/** Id curto para o cartão: sem o prefixo `worker-` e com no máximo 8 caracteres. */
export function shortWorkerId(workerId: string): string {
  const rest = workerId.startsWith('worker-') ? workerId.slice('worker-'.length) : workerId;
  return rest.slice(0, 8);
}

/**
 * Barra de tempo de um worker.
 *
 * @property computeMs cálculo médio do último segundo (sem métricas, o do último tick).
 * @property totalMs cálculo mais o atraso injetado, que o worker espera antes de cada cálculo: é o que o
 *   tick espera dele.
 * @property fraction `totalMs` em relação ao maior, de 0 a 1.
 * @property slowest o maior de todos, com mais de um worker (barra vermelha).
 */
export interface WorkerLoad {
  computeMs: number;
  delayMs: number;
  totalMs: number;
  fraction: number;
  slowest: boolean;
}

/** Barras de tempo dos cartões, na ordem de [workers]. */
export function workerLoads(workers: WorkerView[], computeMsByWorker: Record<string, number> = {}): WorkerLoad[] {
  const loads = workers.map((worker) => {
    const computeMs = computeMsByWorker[worker.workerId] ?? worker.lastComputeMs;
    return { computeMs, delayMs: worker.artificialDelayMs, totalMs: computeMs + worker.artificialDelayMs };
  });
  const max = Math.max(0, ...loads.map((load) => load.totalMs));
  return loads.map((load) => ({
    ...load,
    fraction: max > 0 ? load.totalMs / max : 0,
    slowest: workers.length > 1 && max > 0 && load.totalMs === max,
  }));
}
