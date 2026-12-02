import { worldToScreen } from './camera.js';
import { bodyColor } from './palette.js';
import { conicPoints } from './orbit.js';
import { screenRadius } from './renderer.js';
import { interpolatedPosition } from './store.js';

/** Até onde a trajetória de escape é desenhada, em múltiplos da distância atual ao corpo dominante. */
const ESCAPE_REACH = 3;

/**
 * Desenha o anel em volta do corpo selecionado e, se houver corpo dominante, a órbita prevista (linha
 * tracejada ancorada na posição interpolada do corpo dominante) com o ponto de menor distância.
 *
 * @param {CanvasRenderingContext2D} context contexto 2D.
 * @param {object} store estado da interface.
 * @param {object | null} analysis resultado de `analyzeBody` para o quadro atual, ou `null`.
 * @param {number} now instante do desenho (`performance.now()`).
 */
export function drawSelection(context, store, camera, width, height, now, analysis) {
  if (!analysis || !store.current) return;
  const { frame } = store.current;
  const color = bodyColor(frame.kinds[analysis.index], frame.owner[analysis.index]);
  const { elements, primary } = analysis;
  if (elements) {
    const [cx, cy] = interpolatedPosition(store, primary, now);
    const points = conicPoints(elements, cx, cy, ESCAPE_REACH * elements.distance);
    context.beginPath();
    points.forEach(([x, y], k) => {
      const [sx, sy] = worldToScreen(camera, x, y, width, height);
      if (k === 0) context.moveTo(sx, sy);
      else context.lineTo(sx, sy);
    });
    context.setLineDash([6, 5]);
    context.lineWidth = 1.5;
    context.strokeStyle = color;
    context.stroke();
    context.setLineDash([]);
    const px = cx + elements.periapsis * Math.cos(elements.omega);
    const py = cy + elements.periapsis * Math.sin(elements.omega);
    const [sx, sy] = worldToScreen(camera, px, py, width, height);
    context.beginPath();
    context.arc(sx, sy, 3, 0, Math.PI * 2);
    context.fillStyle = color;
    context.fill();
  }
  const [x, y] = interpolatedPosition(store, analysis.index, now);
  const [sx, sy] = worldToScreen(camera, x, y, width, height);
  context.beginPath();
  context.arc(sx, sy, screenRadius(frame, analysis.index, camera) + 5, 0, Math.PI * 2);
  context.lineWidth = 1.5;
  context.strokeStyle = '#E6EDF3';
  context.stroke();
}
