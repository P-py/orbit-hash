import type { RingPoint } from '../contract/messages.ts';

/**
 * Trecho contíguo do anel que pertence a um worker, em voltas (0 = topo, sentido horário).
 *
 * Num anel de hash consistente, cada nó virtual é dono do trecho que vai do nó anterior até ele; nós
 * vizinhos do mesmo worker viram um trecho só. [start] pode ser negativo no trecho que cruza o topo.
 */
export interface RingArc {
  workerId: string;
  start: number;
  end: number;
}

/** Trechos do anel por worker, a partir dos nós virtuais. */
export function ringArcs(ring: RingPoint[]): RingArc[] {
  if (ring.length === 0) return [];
  const sorted = [...ring].sort((a, b) => a.angle - b.angle);
  const arcs: RingArc[] = [];
  sorted.forEach((point, i) => {
    const start = i === 0 ? sorted[sorted.length - 1].angle - 1 : sorted[i - 1].angle;
    const last = arcs.at(-1);
    if (last && last.workerId === point.workerId) last.end = point.angle;
    else arcs.push({ workerId: point.workerId, start, end: point.angle });
  });
  const first = arcs[0];
  const last = arcs[arcs.length - 1];
  if (arcs.length > 1 && first.workerId === last.workerId) {
    first.start = last.start - 1;
    arcs.pop();
  }
  return arcs;
}

/** Ponto a [turn] voltas do topo, no sentido horário, num círculo de raio [r] e centro ([cx], [cy]). */
export function polar(cx: number, cy: number, r: number, turn: number): [number, number] {
  const angle = 2 * Math.PI * turn;
  return [cx + r * Math.sin(angle), cy - r * Math.cos(angle)];
}

/** Caminho SVG de um trecho de coroa circular, de [start] a [end] voltas. */
export function arcPath(cx: number, cy: number, outer: number, inner: number, start: number, end: number): string {
  const span = Math.min(end - start, 0.9999);
  const large = span > 0.5 ? 1 : 0;
  const [x0, y0] = polar(cx, cy, outer, start);
  const [x1, y1] = polar(cx, cy, outer, start + span);
  const [x2, y2] = polar(cx, cy, inner, start + span);
  const [x3, y3] = polar(cx, cy, inner, start);
  const f = (value: number) => value.toFixed(2);
  return (
    `M${f(x0)} ${f(y0)} A${outer} ${outer} 0 ${large} 1 ${f(x1)} ${f(y1)} ` +
    `L${f(x2)} ${f(y2)} A${inner} ${inner} 0 ${large} 0 ${f(x3)} ${f(y3)} Z`
  );
}

function percent(part: unknown, total: unknown): string {
  const p = Number(part);
  const t = Number(total);
  return t > 0 ? `${Math.round((100 * p) / t)}%` : '0%';
}

/**
 * Comparação didática de um rebalanceamento: "24% dos corpos mudaram de dono (com hash % N seriam 75%)".
 */
export function rebalanceText(moved: unknown, total: unknown, movedIfModulo: unknown): string {
  return `${percent(moved, total)} dos corpos mudaram de dono (com hash % N seriam ${percent(movedIfModulo, total)})`;
}
