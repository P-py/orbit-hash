import { worldToScreen } from './camera.js';
import { bodyColor } from './palette.js';
import { interpolatedPosition } from './store.js';

/** Posições guardadas por corpo: ~5 s de movimento com quadros a 20 Hz. */
const MAX_POINTS = 100;
/** Acima deste número de corpos os rastros desligam sozinhos (`docs/05`). */
export const MAX_TRAIL_BODIES = 500;
/** Acima deste número de corpos, desenha um ponto a cada dois. */
const DECIMATE_ABOVE = 200;
/** Opacidade das faixas do rastro, da mais antiga à mais recente. */
const BAND_ALPHAS = [0.08, 0.18, 0.32, 0.5];

/**
 * Rastros dos corpos: as últimas posições de cada um, no mundo, para desenhar a trajetória recente.
 *
 * @returns {{ enabled: boolean, points: Map<string, number[]>, lastTick: number | null }} estado vazio.
 */
export function createTrails() {
  return { enabled: true, points: new Map(), lastTick: null };
}

/** Apaga todos os rastros (troca de cenário, por exemplo). */
export function clearTrails(trails) {
  trails.points.clear();
  trails.lastTick = null;
}

/**
 * Guarda as posições de um quadro novo.
 *
 * Quadros repetidos do mesmo tick (universo pausado) são ignorados; um tick menor que o anterior indica
 * universo recarregado e apaga tudo. Corpos que sumiram do quadro perdem o rastro.
 *
 * @param {object} frame mensagem `{"type":"state"}`.
 */
export function recordFrame(trails, frame) {
  if (frame.ids.length > MAX_TRAIL_BODIES) {
    clearTrails(trails);
    return;
  }
  if (trails.lastTick !== null && frame.tick < trails.lastTick) clearTrails(trails);
  if (frame.tick === trails.lastTick) return;
  trails.lastTick = frame.tick;
  const seen = new Set();
  for (let i = 0; i < frame.ids.length; i += 1) {
    const id = frame.ids[i];
    seen.add(id);
    let points = trails.points.get(id);
    if (!points) {
      points = [];
      trails.points.set(id, points);
    }
    points.push(frame.x[i], frame.y[i]);
    if (points.length > MAX_POINTS * 2) points.splice(0, 2);
  }
  for (const id of trails.points.keys()) {
    if (!seen.has(id)) trails.points.delete(id);
  }
}

/**
 * Desenha os rastros por baixo dos corpos, esmaecendo do mais antigo para o mais recente.
 *
 * O corpo aparece interpolado entre os dois últimos quadros, então o rastro vai até a penúltima posição
 * guardada e se liga à posição interpolada; assim ele nunca passa à frente do corpo. Os segmentos são
 * agrupados por cor e faixa de opacidade para fazer poucas chamadas de desenho.
 *
 * @param {CanvasRenderingContext2D} context contexto 2D.
 * @param {object} store estado da interface.
 * @param {number} now instante do desenho (`performance.now()`).
 * @param {string | null} highlightId corpo cujo rastro é desenhado em destaque, se houver.
 */
export function drawTrails(context, trails, store, camera, width, height, now, highlightId = null) {
  if (!trails.enabled || !store.current) return;
  const { frame, indexById } = store.current;
  if (frame.ids.length > MAX_TRAIL_BODIES) return;
  const stride = frame.ids.length > DECIMATE_ABOVE ? 4 : 2;
  const paths = new Map();
  let highlight = null;
  for (const [id, points] of trails.points) {
    const i = indexById.get(id);
    if (i === undefined || points.length < 4) continue;
    const color = bodyColor(frame.kinds[i], frame.owner[i]);
    const screen = toScreen(points, interpolatedPosition(store, i, now), camera, width, height, stride);
    if (id === highlightId) highlight = { screen, color };
    addBands(paths, color, screen);
  }
  context.lineWidth = 1;
  for (const [key, path] of paths) {
    const [color, band] = key.split('|');
    context.globalAlpha = BAND_ALPHAS[Number(band)];
    context.strokeStyle = color;
    context.stroke(path);
  }
  context.globalAlpha = 1;
  if (highlight) strokeHighlight(context, highlight);
}

function toScreen(points, [bx, by], camera, width, height, stride) {
  const screen = [];
  const last = points.length - 2;
  for (let k = last - 2; k >= 0; k -= stride) screen.push(worldToScreen(camera, points[k], points[k + 1], width, height));
  screen.reverse();
  screen.push(worldToScreen(camera, bx, by, width, height));
  return screen;
}

function addBands(paths, color, screen) {
  const bands = BAND_ALPHAS.length;
  for (let k = 1; k < screen.length; k += 1) {
    const band = Math.min(bands - 1, Math.floor(((k - 1) * bands) / (screen.length - 1)));
    const key = `${color}|${band}`;
    let path = paths.get(key);
    if (!path) {
      path = new Path2D();
      paths.set(key, path);
    }
    path.moveTo(screen[k - 1][0], screen[k - 1][1]);
    path.lineTo(screen[k][0], screen[k][1]);
  }
}

function strokeHighlight(context, { screen, color }) {
  context.beginPath();
  context.moveTo(screen[0][0], screen[0][1]);
  for (let k = 1; k < screen.length; k += 1) context.lineTo(screen[k][0], screen[k][1]);
  context.lineWidth = 2;
  context.strokeStyle = color;
  context.stroke();
}
