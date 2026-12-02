import type { ClientMessage, SpawnKind, StateFrame } from '../contract/messages.ts';
import { type Camera, screenToWorld, type Viewport } from './camera.ts';
import { type BodyState, referenceBody } from './orbit.ts';

/** Arraste, em pixels, que corresponde à velocidade de referência. */
export const REFERENCE_DRAG_PX = 100;
/** Arraste mínimo para contar como seta; abaixo disso, a velocidade é zero. */
export const MIN_DRAG_PX = 4;
/** Maior impulso aceito pelo domínio (`docs/03` §3). */
export const MAX_IMPULSE = 50;
/**
 * Piso, em pixels de tela, da distância ao corpo de referência no cálculo da velocidade circular, para
 * que criar ou empurrar algo colado na estrela não gere velocidades absurdas.
 */
const MIN_DISTANCE_PX = 20;

/** Ferramenta da barra. */
export type ToolId = 'SELECT' | SpawnKind | 'PUSH';

/**
 * Descrição de uma ferramenta.
 *
 * @property massRange faixa de massa relativa à estrela principal (`docs/05`); nula para Selecionar e Empurrar.
 */
export interface Tool {
  label: string;
  shortcut: string;
  kind: SpawnKind | null;
  massRange: [number, number] | null;
}

/**
 * Ferramentas, na ordem da barra. O asteroide não tem faixa definida em `docs/05` e usa 1e-10 a 1e-6
 * (decisão registrada em `docs/02`).
 */
export const TOOLS: Record<ToolId, Tool> = {
  SELECT: { label: 'Selecionar', shortcut: 'V', kind: null, massRange: null },
  PLANET: { label: 'Planeta', shortcut: 'P', kind: 'PLANET', massRange: [1e-6, 1e-2] },
  STAR: { label: 'Estrela', shortcut: 'E', kind: 'STAR', massRange: [0.1, 1] },
  ASTEROID: { label: 'Asteroide', shortcut: 'A', kind: 'ASTEROID', massRange: [1e-10, 1e-6] },
  BLACK_HOLE: { label: 'Buraco negro', shortcut: 'B', kind: 'BLACK_HOLE', massRange: [1, 10] },
  PUSH: { label: 'Empurrar', shortcut: 'G', kind: null, massRange: null },
};

const HELP = {
  SELECT: 'Clique num corpo para ver as informações e a órbita prevista. Esc fecha.',
  PUSH: 'Clique num corpo e arraste: a seta é o empurrão (variação de velocidade).',
  SPAWN:
    'Pressione onde o corpo vai nascer e arraste: a seta é a velocidade inicial. Cem pixels de seta dão a ' +
    'velocidade de uma órbita circular naquele ponto (sem estrela, cem pixels por unidade de tempo).',
};

/** Explicação curta de como usar a ferramenta. */
export function toolHelp(toolId: ToolId): string {
  return toolId === 'SELECT' || toolId === 'PUSH' ? HELP[toolId] : HELP.SPAWN;
}

/**
 * Massa escolhida no slider, interpolada em escala logarítmica dentro da faixa da ferramenta.
 *
 * @param slider posição do slider, de 0 a 1.
 * @param referenceMass massa da estrela principal.
 */
export function massFor(range: [number, number], slider: number, referenceMass: number): number {
  const [low, high] = range;
  const exponent = Math.log10(low) + (Math.log10(high) - Math.log10(low)) * Math.min(1, Math.max(0, slider));
  return 10 ** exponent * referenceMass;
}

/**
 * Velocidade circular √(G·M/r) em torno do corpo `reference` no ponto (x, y), com a distância limitada
 * por baixo a `minDistance` para não explodir perto do próprio corpo.
 */
export function referenceSpeed(frame: StateFrame, reference: number, x: number, y: number, minDistance: number): number {
  const distance = Math.max(Math.hypot(x - frame.x[reference], y - frame.y[reference]), minDistance, 1e-12);
  return Math.sqrt((frame.g * frame.m[reference]) / distance);
}

/**
 * Converte um arraste na tela num vetor velocidade no mundo: a direção é a da seta e o módulo é
 * proporcional ao comprimento ([REFERENCE_DRAG_PX] pixels = `speed`).
 *
 * @returns zero para arrastes menores que [MIN_DRAG_PX].
 */
export function dragVelocity(start: [number, number], end: [number, number], speed: number): [number, number] {
  const dx = end[0] - start[0];
  const dy = end[1] - start[1];
  const length = Math.hypot(dx, dy);
  if (length < MIN_DRAG_PX) return [0, 0];
  const magnitude = (speed * length) / REFERENCE_DRAG_PX;
  return [(dx / length) * magnitude, (-dy / length) * magnitude];
}

/** Limita o módulo de um vetor a `max`. */
export function clampLength([x, y]: [number, number], max: number): [number, number] {
  const length = Math.hypot(x, y);
  if (length <= max) return [x, y];
  return [(x / length) * max, (y / length) * max];
}

/**
 * Velocidade que [REFERENCE_DRAG_PX] pixels de seta representam no ponto (x, y): a circular em torno da
 * estrela principal ou, no universo vazio, percorrer os mesmos pixels de tela em 1 unidade de tempo.
 */
function speedScale(frame: StateFrame, camera: Camera, x: number, y: number): number {
  const reference = referenceBody(frame);
  if (reference < 0) return REFERENCE_DRAG_PX / camera.scale;
  return referenceSpeed(frame, reference, x, y, MIN_DISTANCE_PX / camera.scale);
}

/**
 * Corpo que o estilingue vai criar: posição no início do arraste, velocidade pela seta e massa pelo
 * slider. Serve para o comando e para a prévia da trajetória.
 */
export function spawnProbe(
  frame: StateFrame,
  camera: Camera,
  view: Viewport,
  range: [number, number],
  slider: number,
  start: [number, number],
  end: [number, number],
): BodyState {
  const [x, y] = screenToWorld(camera, view, start[0], start[1]);
  const [vx, vy] = dragVelocity(start, end, speedScale(frame, camera, x, y));
  const reference = referenceBody(frame);
  return { x, y, vx, vy, m: massFor(range, slider, reference < 0 ? 1 : frame.m[reference]) };
}

/** Comando `spawn` do corpo hipotético. */
export function spawnCommand(kind: SpawnKind, probe: BodyState): ClientMessage {
  return { type: 'spawn', kind, mass: probe.m, x: probe.x, y: probe.y, vx: probe.vx, vy: probe.vy };
}

/**
 * Comando `impulse` para o corpo `index` pelo arraste de `start` a `end`, limitado a [MAX_IMPULSE].
 *
 * @returns `null` quando o arraste é curto demais para virar empurrão.
 */
export function impulseCommand(
  frame: StateFrame,
  camera: Camera,
  index: number,
  start: [number, number],
  end: [number, number],
): ClientMessage | null {
  const speed = speedScale(frame, camera, frame.x[index], frame.y[index]);
  const [dvx, dvy] = clampLength(dragVelocity(start, end, speed), MAX_IMPULSE);
  if (dvx === 0 && dvy === 0) return null;
  return { type: 'impulse', bodyId: frame.ids[index], dvx, dvy };
}
