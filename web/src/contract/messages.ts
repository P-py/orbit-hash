/** Situação do universo (`RunState` do contrato). */
export type RunState = 'RUNNING' | 'PAUSED' | 'WAITING_FOR_WORKERS' | 'BENCHMARKING';

/**
 * Quadro de estado em "estrutura de arrays" (`docs/04` §7.2): o índice `i` é o mesmo corpo em todos os
 * arrays.
 *
 * @property g constante gravitacional do cenário.
 * @property kinds número do tipo no contrato (1 = estrela, 2 = planeta, 3 = lua, 4 = asteroide, 5 = buraco negro).
 * @property owner índice de cor do worker dono; -1 sem worker.
 */
export interface StateFrame {
  type: 'state';
  tick: number;
  simTime: number;
  state: RunState;
  g: number;
  ids: string[];
  kinds: number[];
  x: number[];
  y: number[];
  vx: number[];
  vy: number[];
  r: number[];
  m: number[];
  owner: number[];
}

/** Boas-vindas do gateway ao abrir o WebSocket. */
export interface WelcomeMessage {
  type: 'welcome';
  gatewayId: string;
  sessionId: string;
}

/** Evento de domínio repassado pelo gateway; o conteúdo de `data` depende de `key`. */
export interface EventMessage {
  type: 'event';
  key: string;
  tick: number;
  data: Record<string, unknown>;
}

/** Erro de um comando desta sessão (validação, limite de taxa, fila indisponível). */
export interface ErrorMessage {
  type: 'error';
  message: string;
}

/** Situação de um worker no registro do coordenador. */
export type WorkerStatus = 'ALIVE' | 'DEAD';

/**
 * Worker no painel do cluster.
 *
 * @property lastComputeMs tempo de cálculo no último tick, sem o atraso injetado.
 * @property colorIndex índice estável de cor (0..7), na ordem de registro.
 */
export interface WorkerView {
  workerId: string;
  address: string;
  status: WorkerStatus;
  assignedBodies: number;
  lastComputeMs: number;
  artificialDelayMs: number;
  colorIndex: number;
}

/** Nó virtual do anel de hash, com ângulo normalizado em [0, 1). */
export interface RingPoint {
  workerId: string;
  angle: number;
}

/** Workers e anel de hash (`GET /api/cluster`). */
export interface ClusterView {
  workers: WorkerView[];
  ring: RingPoint[];
  virtualNodesPerWorker: number;
}

/** Visão do cluster difundida quando ela muda e a cada 5 s. */
export interface ClusterMessage extends ClusterView {
  type: 'cluster';
}

/**
 * Métricas do último segundo de simulação.
 *
 * @property avgOverheadMs média de `tick − maior tempo de cálculo`: o custo de coordenar.
 * @property computeMsByWorker tempo médio de cálculo de cada worker, sem o atraso injetado.
 */
export interface MetricsMessage {
  type: 'metrics';
  ticksPerSecond: number;
  avgTickMs: number;
  avgOverheadMs: number;
  computeMsByWorker: Record<string, number>;
}

/** O coordenador parou de publicar quadros há mais de 2 s (`available: false`) ou voltou. */
export interface CoordinatorMessage {
  type: 'coordinator';
  available: boolean;
}

/** Mensagem recebida do gateway; tipos que a interface ainda não trata chegam como `unknown`. */
export type ServerMessage =
  | StateFrame
  | WelcomeMessage
  | EventMessage
  | ErrorMessage
  | ClusterMessage
  | MetricsMessage
  | CoordinatorMessage
  | { type: 'unknown' };

/** Tipo de corpo aceito no comando `spawn`. */
export type SpawnKind = 'STAR' | 'PLANET' | 'ASTEROID' | 'BLACK_HOLE';

/** Mensagem enviada ao gateway. */
export type ClientMessage =
  | { type: 'hello'; nickname: string }
  | { type: 'spawn'; kind: SpawnKind; mass: number; x: number; y: number; vx: number; vy: number }
  | { type: 'impulse'; bodyId: string; dvx: number; dvy: number }
  | { type: 'remove'; bodyId: string };

const KNOWN_TYPES = new Set(['state', 'welcome', 'event', 'error', 'cluster', 'metrics', 'coordinator']);

/**
 * Interpreta o texto de uma mensagem do gateway.
 *
 * @returns a mensagem, `{type: 'unknown'}` para tipos que a interface não conhece, ou
 *   `null` se o texto não é um objeto JSON com `type`.
 */
export function parseServerMessage(text: string): ServerMessage | null {
  let value: unknown;
  try {
    value = JSON.parse(text);
  } catch {
    return null;
  }
  if (typeof value !== 'object' || value === null || typeof (value as { type?: unknown }).type !== 'string') {
    return null;
  }
  const message = value as { type: string };
  return KNOWN_TYPES.has(message.type) ? (message as ServerMessage) : { type: 'unknown' };
}

/** Situação do universo em `GET /api/universe/status`. */
export interface UniverseStatus {
  universeId: string;
  scenarioId: string;
  tick: number;
  simTime: number;
  bodyCount: number;
  state: RunState;
  activeWorkers: number;
}

/** Cenário do catálogo em `GET /api/scenarios`. */
export interface ScenarioSummary {
  id: string;
  name: string;
  description: string;
  defaultBodyCount: number;
  acceptsBodyCount: boolean;
}

/** Identificação do gateway em `GET /api/gateway`. */
export interface GatewayInfo {
  gatewayId: string;
  connectedSessions: number;
}

/**
 * Resultado de `POST /api/chaos/workers/{id}/delay|crash`.
 *
 * @property message texto em português, também quando nada foi aplicado.
 */
export interface FaultResult {
  applied: boolean;
  message: string;
}
