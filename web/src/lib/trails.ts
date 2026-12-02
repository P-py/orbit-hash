import type { StateFrame } from '../contract/messages.ts';

/** Posições guardadas por corpo: ~5 s de movimento com quadros a 20 Hz. */
export const MAX_TRAIL_POINTS = 100;
/** Acima deste número de corpos os rastros desligam sozinhos (`docs/05`). */
export const MAX_TRAIL_BODIES = 500;
/** Acima deste número de corpos, o rastro desenha uma posição a cada duas. */
const DECIMATE_ABOVE = 200;

/**
 * Rastros dos corpos: as últimas posições de cada um, no mundo.
 *
 * @property points por corpo, `[x0, y0, x1, y1, …]` do mais antigo ao mais recente.
 * @property lastTick tick do último quadro guardado.
 */
export interface Trails {
  points: Map<string, number[]>;
  lastTick: number | null;
}

/** Rastros vazios. */
export function createTrails(): Trails {
  return { points: new Map(), lastTick: null };
}

/** Apaga todos os rastros. */
export function clearTrails(trails: Trails): void {
  trails.points.clear();
  trails.lastTick = null;
}

/**
 * Guarda as posições de um quadro novo.
 *
 * Quadros repetidos do mesmo tick (universo pausado) são ignorados; um tick menor que o anterior indica
 * universo recarregado e apaga tudo. Corpos que sumiram do quadro perdem o rastro. Com mais de
 * [MAX_TRAIL_BODIES] corpos, nada é guardado.
 */
export function recordFrame(trails: Trails, frame: StateFrame): void {
  if (frame.ids.length > MAX_TRAIL_BODIES) {
    clearTrails(trails);
    return;
  }
  if (trails.lastTick !== null && frame.tick < trails.lastTick) clearTrails(trails);
  if (frame.tick === trails.lastTick) return;
  trails.lastTick = frame.tick;
  const seen = new Set<string>();
  for (let i = 0; i < frame.ids.length; i += 1) {
    const id = frame.ids[i];
    seen.add(id);
    let points = trails.points.get(id);
    if (!points) {
      points = [];
      trails.points.set(id, points);
    }
    points.push(frame.x[i], frame.y[i]);
    if (points.length > MAX_TRAIL_POINTS * 2) points.splice(0, 2);
  }
  for (const id of trails.points.keys()) {
    if (!seen.has(id)) trails.points.delete(id);
  }
}

/** Passo no array `[x0, y0, …]` entre as posições desenhadas: 2 = todas, 4 = uma a cada duas (muitos corpos). */
export function trailStride(bodyCount: number): number {
  return bodyCount > DECIMATE_ABOVE ? 4 : 2;
}

/**
 * Linha do rastro, do ponto mais antigo ao corpo.
 *
 * O corpo aparece interpolado entre os dois últimos quadros, então o rastro vai até a penúltima posição
 * guardada e se liga à posição atual do corpo (`head`); assim ele nunca passa à frente do corpo.
 *
 * @param points posições guardadas, `[x0, y0, …]`.
 * @param head posição interpolada do corpo, no mundo.
 * @param project conversão do mundo para a tela.
 */
export function trailPolyline(
  points: number[],
  head: [number, number],
  stride: number,
  project: (x: number, y: number) => [number, number],
): [number, number][] {
  const line: [number, number][] = [];
  const last = points.length - 2;
  for (let k = last - 2; k >= 0; k -= stride) line.push(project(points[k], points[k + 1]));
  line.reverse();
  line.push(project(head[0], head[1]));
  return line;
}

/**
 * Faixa de opacidade do segmento `k` (de 1 a `length − 1`) numa linha de `length` pontos: 0 para os
 * mais antigos, `bands − 1` para os mais recentes.
 */
export function bandOf(k: number, length: number, bands: number): number {
  return Math.min(bands - 1, Math.floor(((k - 1) * bands) / (length - 1)));
}
