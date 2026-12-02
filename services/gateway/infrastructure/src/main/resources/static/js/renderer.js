import { BACKGROUND, bodyColor, KIND_NAMES, MIN_RADIUS_PX } from './palette.js';
import { worldToScreen } from './camera.js';
import { interpolatedPosition } from './store.js';

const BLACK_HOLE_RING = '#B07AA1';

/**
 * Pinta o fundo do canvas.
 *
 * @param {CanvasRenderingContext2D} context contexto 2D, já escalado para a densidade de pixels.
 * @param {number} width largura em pixels CSS.
 * @param {number} height altura em pixels CSS.
 */
export function clearCanvas(context, width, height) {
  context.fillStyle = BACKGROUND;
  context.fillRect(0, 0, width, height);
}

/**
 * Raio de um corpo na tela: o raio real na escala atual, com um mínimo por tipo para continuar visível.
 *
 * @param {number} i índice do corpo no quadro.
 * @returns {number} raio em pixels.
 */
export function screenRadius(frame, i, camera) {
  return Math.max(MIN_RADIUS_PX[KIND_NAMES[frame.kinds[i]]] ?? 1.5, frame.r[i] * camera.scale);
}

/**
 * Desenha os corpos do último quadro recebido, nas posições interpoladas.
 *
 * @param {CanvasRenderingContext2D} context contexto 2D.
 * @param {object} store estado da interface.
 * @param {object} camera câmera atual.
 * @param {number} width largura em pixels CSS.
 * @param {number} height altura em pixels CSS.
 * @param {number} now instante do desenho (`performance.now()`).
 */
export function drawBodies(context, store, camera, width, height, now) {
  if (!store.current) return;
  const frame = store.current.frame;
  for (let i = 0; i < frame.ids.length; i += 1) {
    const [x, y] = interpolatedPosition(store, i, now);
    const [sx, sy] = worldToScreen(camera, x, y, width, height);
    const radius = screenRadius(frame, i, camera);
    if (sx < -radius || sy < -radius || sx > width + radius || sy > height + radius) continue;
    drawBody(context, sx, sy, radius, KIND_NAMES[frame.kinds[i]], bodyColor(frame.kinds[i], frame.owner[i]));
  }
}

function drawBody(context, sx, sy, radius, kindName, color) {
  context.beginPath();
  context.arc(sx, sy, radius, 0, Math.PI * 2);
  if (kindName === 'BLACK_HOLE') {
    context.fillStyle = '#000000';
    context.fill();
    context.lineWidth = 2;
    context.strokeStyle = color === '#111111' ? BLACK_HOLE_RING : color;
    context.stroke();
    return;
  }
  context.fillStyle = color;
  context.fill();
}
