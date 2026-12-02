import type { StateFrame } from '../contract/messages.ts';
import { kindName } from './palette.ts';

/** Posição, velocidade e massa de um corpo, existente ou hipotético (prévia do estilingue). */
export interface BodyState {
  x: number;
  y: number;
  vx: number;
  vy: number;
  m: number;
}

/**
 * Elementos da órbita kepleriana de dois corpos.
 *
 * @property mu `G·(M + m)`.
 * @property omega ângulo do ponto de menor distância (radianos).
 * @property p semi-latus rectum.
 * @property a semieixo maior; infinito nas trajetórias de escape.
 * @property distance distância atual ao corpo dominante.
 * @property bound `true` para elipse (e < 1).
 */
export interface OrbitalElements {
  mu: number;
  e: number;
  omega: number;
  p: number;
  a: number;
  periapsis: number;
  apoapsis: number;
  period: number;
  distance: number;
  bound: boolean;
}

/**
 * Análise de um corpo para o cartão e para o desenho.
 *
 * @property primary índice do corpo dominante, ou -1.
 * @property elements nulo sem corpo dominante ou em trajetória radial.
 */
export interface BodyAnalysis {
  index: number;
  primary: number;
  elements: OrbitalElements | null;
}

/** Estado do corpo `i` do quadro. */
export function bodyState(frame: StateFrame, i: number): BodyState {
  return { x: frame.x[i], y: frame.y[i], vx: frame.vx[i], vy: frame.vy[i], m: frame.m[i] };
}

/**
 * Corpo de referência do cenário: a estrela mais massiva ou, sem estrelas, o corpo mais massivo.
 *
 * @returns índice no quadro, ou -1 se o quadro está vazio.
 */
export function referenceBody(frame: StateFrame): number {
  let best = -1;
  let bestIsStar = false;
  for (let i = 0; i < frame.ids.length; i += 1) {
    const isStar = kindName(frame.kinds[i]) === 'STAR';
    const better = best < 0 || (isStar && !bestIsStar) || (isStar === bestIsStar && frame.m[i] > frame.m[best]);
    if (better) {
      best = i;
      bestIsStar = isStar;
    }
  }
  return best;
}

/**
 * Corpo em torno do qual `body` orbita.
 *
 * Percorre os corpos mais massivos que ele, do mais próximo ao mais distante, e escolhe o primeiro ao
 * qual ele está gravitacionalmente preso (energia de dois corpos negativa) e dentro da esfera de Hill
 * desse corpo em relação ao corpo de referência, `d · ∛(m / 3M)`. O corpo de referência é aceito sem
 * essas condições. Assim uma lua orbita seu planeta e um planeta orbita a estrela.
 *
 * Complexidade: O(n log n) por chamada (ordenação dos candidatos), feita só para o corpo selecionado
 * ou para a prévia do estilingue.
 *
 * @param self índice do próprio corpo no quadro, para ignorá-lo; -1 para um corpo hipotético.
 * @returns índice do corpo dominante, ou -1 quando nenhum corpo é mais massivo que ele.
 */
export function dominantBody(frame: StateFrame, body: BodyState, self = -1): number {
  const reference = referenceBody(frame);
  if (reference < 0) return -1;
  const candidates: [number, number][] = [];
  for (let j = 0; j < frame.ids.length; j += 1) {
    if (j !== self && frame.m[j] > body.m) candidates.push([Math.hypot(body.x - frame.x[j], body.y - frame.y[j]), j]);
  }
  candidates.sort((a, b) => a[0] - b[0]);
  for (const [d, j] of candidates) {
    if (j === reference) return j;
    const toReference = Math.hypot(frame.x[j] - frame.x[reference], frame.y[j] - frame.y[reference]);
    const hill = toReference * Math.cbrt(frame.m[j] / (3 * frame.m[reference]));
    if (d < hill && isBound(frame.g, body, bodyState(frame, j))) return j;
  }
  return -1;
}

function isBound(g: number, body: BodyState, primary: BodyState): boolean {
  const speed2 = (body.vx - primary.vx) ** 2 + (body.vy - primary.vy) ** 2;
  const distance = Math.hypot(body.x - primary.x, body.y - primary.y);
  return speed2 / 2 - (g * (body.m + primary.m)) / distance < 0;
}

/**
 * Elementos da órbita kepleriana de `body` em torno de `primary`, a partir da posição e da velocidade
 * relativas atuais: a "órbita osculante".
 *
 * Usa o vetor excentricidade `e = ((v² − μ/r)·r − (r·v)·v) / μ`, com `μ = G·(M + m)`, e o semi-latus
 * rectum `p = h²/μ`, onde `h` é o momento angular específico. A cônica é `r(θ) = p / (1 + e·cos(θ − ω))`.
 *
 * @returns `null` para trajetória radial (sem momento angular), que não forma cônica.
 */
export function orbitalElements(g: number, body: BodyState, primary: BodyState): OrbitalElements | null {
  const rx = body.x - primary.x;
  const ry = body.y - primary.y;
  const vx = body.vx - primary.vx;
  const vy = body.vy - primary.vy;
  const mu = g * (body.m + primary.m);
  const r = Math.hypot(rx, ry);
  const v2 = vx * vx + vy * vy;
  const h = rx * vy - ry * vx;
  const p = (h * h) / mu;
  if (r === 0 || p < 1e-9 * r) return null;
  const radial = rx * vx + ry * vy;
  const ex = ((v2 - mu / r) * rx - radial * vx) / mu;
  const ey = ((v2 - mu / r) * ry - radial * vy) / mu;
  const e = Math.hypot(ex, ey);
  const bound = e < 1;
  const a = bound ? p / (1 - e * e) : Infinity;
  return {
    mu,
    e,
    omega: Math.atan2(ey, ex),
    p,
    a,
    periapsis: p / (1 + e),
    apoapsis: bound ? p / (1 - e) : Infinity,
    period: bound ? 2 * Math.PI * Math.sqrt((a * a * a) / mu) : Infinity,
    distance: r,
    bound,
  };
}

/**
 * Pontos da cônica no mundo, relativos ao corpo dominante em (cx, cy).
 *
 * Elipse: a volta completa. Trajetória de escape (e ≥ 1): só o ramo em que a cônica existe, cortado em
 * `maxDistance` do corpo dominante.
 *
 * @returns pontos em ordem ao longo da curva.
 */
export function conicPoints(
  elements: OrbitalElements,
  cx: number,
  cy: number,
  maxDistance: number,
  segments = 256,
): [number, number][] {
  const { e, p, omega } = elements;
  let limit = Math.PI;
  if (!elements.bound) {
    const asymptote = e > 1 ? Math.acos(-1 / e) : Math.PI;
    const cut = Math.acos(Math.min(1, Math.max(-1, (p / maxDistance - 1) / e)));
    limit = Math.min(asymptote - 1e-6, cut);
  }
  const points: [number, number][] = [];
  for (let k = 0; k <= segments; k += 1) {
    const nu = -limit + (2 * limit * k) / segments;
    const r = p / (1 + e * Math.cos(nu));
    points.push([cx + r * Math.cos(omega + nu), cy + r * Math.sin(omega + nu)]);
  }
  return points;
}

/** Corpo dominante e órbita prevista do corpo `index` do quadro. */
export function analyzeBody(frame: StateFrame, index: number): BodyAnalysis {
  const body = bodyState(frame, index);
  const primary = dominantBody(frame, body, index);
  return { index, primary, elements: primary < 0 ? null : orbitalElements(frame.g, body, bodyState(frame, primary)) };
}

/**
 * Órbita prevista de um corpo que ainda não existe (prévia do estilingue).
 *
 * @returns corpo dominante (-1 se nenhum) e elementos da órbita em torno dele.
 */
export function analyzeProbe(frame: StateFrame, probe: BodyState): Omit<BodyAnalysis, 'index'> {
  const primary = dominantBody(frame, probe);
  return { primary, elements: primary < 0 ? null : orbitalElements(frame.g, probe, bodyState(frame, primary)) };
}
