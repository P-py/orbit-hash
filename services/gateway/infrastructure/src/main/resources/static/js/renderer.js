import { BACKGROUND, bodyColor, KIND_NAMES, MIN_RADIUS_PX } from './palette.js';
import { worldToScreen } from './camera.js';
import { interpolatedPosition } from './store.js';

const BLACK_HOLE_RING = '#B07AA1';

/**
 * Desenha o universo no canvas a partir do último quadro recebido.
 *
 * @param {CanvasRenderingContext2D} context contexto 2D, já escalado para a densidade de pixels.
 * @param {object} store estado da interface.
 * @param {object} camera câmera atual.
 * @param {number} width largura em pixels CSS.
 * @param {number} height altura em pixels CSS.
 * @param {number} now instante do desenho (`performance.now()`).
 */
export function render(context, store, camera, width, height, now) {
  context.fillStyle = BACKGROUND;
  context.fillRect(0, 0, width, height);
  if (!store.current) return;
  const frame = store.current.frame;
  for (let i = 0; i < frame.ids.length; i += 1) {
    const [x, y] = interpolatedPosition(store, i, now);
    const [sx, sy] = worldToScreen(camera, x, y, width, height);
    const kindName = KIND_NAMES[frame.kinds[i]];
    const radius = Math.max(MIN_RADIUS_PX[kindName] ?? 1.5, frame.r[i] * camera.scale);
    if (sx < -radius || sy < -radius || sx > width + radius || sy > height + radius) continue;
    drawBody(context, sx, sy, radius, kindName, bodyColor(frame.kinds[i], frame.owner[i]));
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
