import { KIND_NAMES } from './palette.js';

/**
 * Corpo de referência do cenário: a estrela mais massiva ou, sem estrelas, o corpo mais massivo.
 *
 * @param {object} frame mensagem `{"type":"state"}`.
 * @returns {{ index: number, x: number, y: number, m: number } | null} `null` se o quadro está vazio.
 */
export function referenceBody(frame) {
  let best = -1;
  let bestIsStar = false;
  for (let i = 0; i < frame.ids.length; i += 1) {
    const isStar = KIND_NAMES[frame.kinds[i]] === 'STAR';
    const better = best < 0 || (isStar && !bestIsStar) || (isStar === bestIsStar && frame.m[i] > frame.m[best]);
    if (better) {
      best = i;
      bestIsStar = isStar;
    }
  }
  if (best < 0) return null;
  return { index: best, x: frame.x[best], y: frame.y[best], m: frame.m[best] };
}

/**
 * Corpo em torno do qual o corpo [index] orbita.
 *
 * Percorre os corpos mais massivos que ele, do mais próximo ao mais distante, e escolhe o primeiro ao
 * qual ele está gravitacionalmente preso (energia de dois corpos negativa) e dentro da esfera de Hill
 * desse corpo em relação ao corpo de referência, `d · ∛(m / 3M)`. O corpo de referência é aceito sem
 * essas condições. Assim uma lua orbita seu planeta e um planeta orbita a estrela.
 *
 * Complexidade: O(n log n) por chamada (ordenação dos candidatos), feita só para o corpo selecionado.
 *
 * @param {object} frame quadro com `x`, `y`, `vx`, `vy`, `m` e `kinds`.
 * @param {number} index corpo selecionado.
 * @returns {number} índice do corpo dominante, ou -1 quando nenhum corpo é mais massivo que ele.
 */
export function dominantBody(frame, index) {
  const reference = referenceBody(frame);
  if (!reference) return -1;
  const mass = frame.m[index];
  const candidates = [];
  for (let j = 0; j < frame.ids.length; j += 1) {
    if (j !== index && frame.m[j] > mass) candidates.push([distance(frame, index, j), j]);
  }
  candidates.sort((a, b) => a[0] - b[0]);
  for (const [d, j] of candidates) {
    if (j === reference.index) return j;
    const hill = distance(frame, j, reference.index) * Math.cbrt(frame.m[j] / (3 * reference.m));
    if (d < hill && isBound(frame, index, j)) return j;
  }
  return -1;
}

function distance(frame, a, b) {
  return Math.hypot(frame.x[a] - frame.x[b], frame.y[a] - frame.y[b]);
}

function isBound(frame, index, primary) {
  const g = frame.g ?? 1;
  const speed2 = (frame.vx[index] - frame.vx[primary]) ** 2 + (frame.vy[index] - frame.vy[primary]) ** 2;
  return speed2 / 2 - (g * (frame.m[index] + frame.m[primary])) / distance(frame, index, primary) < 0;
}

/**
 * Elementos da órbita kepleriana (problema de dois corpos) do corpo [index] em torno de [primary], a
 * partir da posição e da velocidade relativas atuais: a "órbita osculante".
 *
 * Usa o vetor excentricidade `e = ((v² − μ/r)·r − (r·v)·v) / μ`, com `μ = G·(M + m)`, e o semi-latus
 * rectum `p = h²/μ`, onde `h` é o momento angular específico. A cônica é `r(θ) = p / (1 + e·cos(θ − ω))`.
 *
 * @returns {object | null} `{ mu, e, omega, p, a, periapsis, apoapsis, period, distance, bound }`, ou
 *   `null` para trajetória radial (sem momento angular), que não forma cônica.
 */
export function orbitalElements(frame, index, primary) {
  const rx = frame.x[index] - frame.x[primary];
  const ry = frame.y[index] - frame.y[primary];
  const vx = frame.vx[index] - frame.vx[primary];
  const vy = frame.vy[index] - frame.vy[primary];
  const mu = (frame.g ?? 1) * (frame.m[index] + frame.m[primary]);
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
 * @param {object} elements resultado de [orbitalElements].
 * @param {number} maxDistance maior distância desenhada nas trajetórias de escape.
 * @returns {[number, number][]} pontos em ordem ao longo da curva.
 */
export function conicPoints(elements, cx, cy, maxDistance, segments = 256) {
  const { e, p, omega } = elements;
  let limit = Math.PI;
  if (!elements.bound) {
    const asymptote = e > 1 ? Math.acos(-1 / e) : Math.PI;
    const cut = Math.acos(Math.min(1, Math.max(-1, (p / maxDistance - 1) / e)));
    limit = Math.min(asymptote - 1e-6, cut);
  }
  const points = [];
  for (let k = 0; k <= segments; k += 1) {
    const nu = -limit + (2 * limit * k) / segments;
    const r = p / (1 + e * Math.cos(nu));
    points.push([cx + r * Math.cos(omega + nu), cy + r * Math.sin(omega + nu)]);
  }
  return points;
}

/**
 * Análise do corpo [index] para o cartão e para o desenho: corpo dominante e órbita prevista.
 *
 * @returns {{ index: number, primary: number, elements: object | null }} `primary` é -1 quando não há
 *   corpo dominante; `elements` é `null` sem corpo dominante ou em trajetória radial.
 */
export function analyzeBody(frame, index) {
  const primary = dominantBody(frame, index);
  return { index, primary, elements: primary < 0 ? null : orbitalElements(frame, index, primary) };
}
