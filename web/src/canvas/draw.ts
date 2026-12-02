import type { StateFrame } from '../contract/messages.ts';
import { type Camera, scaleBar, type Viewport, worldToScreen } from '../lib/camera.ts';
import { formatNumber } from '../lib/format.ts';
import { type FrameBuffer, interpolatedPosition } from '../lib/frames.ts';
import { type SpatialGrid, spatialGrid } from '../lib/grid.ts';
import { type BodyAnalysis, type BodyState, conicPoints, type OrbitalElements } from '../lib/orbit.ts';
import { BACKGROUND, bodyColor, kindName, KIND_COLORS } from '../lib/palette.ts';
import { screenRadius } from '../lib/picking.ts';
import { MIN_DRAG_PX } from '../lib/slingshot.ts';
import { bandOf, MAX_TRAIL_BODIES, trailPolyline, trailStride, type Trails } from '../lib/trails.ts';
import type { Gesture } from '../state/live.ts';

const BLACK_HOLE_RING = '#B07AA1';
const ARROW_COLOR = '#E6EDF3';
/** Opacidade das faixas do rastro, da mais antiga à mais recente. */
const BAND_ALPHAS = [0.08, 0.18, 0.32, 0.5];
/** Até onde a trajetória de escape é desenhada, em múltiplos da distância atual ao corpo dominante. */
const ESCAPE_REACH = 3;

/** Contexto comum a todos os desenhos de um quadro de animação. */
export interface Scene {
  context: CanvasRenderingContext2D;
  buffer: FrameBuffer;
  camera: Camera;
  view: Viewport;
  now: number;
  colorByWorker: boolean;
}

/** Cor do corpo [i]: a do worker dono com "cor por worker" ligada, senão a do tipo. */
function colorOf(scene: Scene, frame: StateFrame, i: number): string {
  return bodyColor(frame.kinds[i], scene.colorByWorker ? frame.owner[i] : -1);
}

/** Pinta o fundo. */
export function clearCanvas({ context, view }: Scene): void {
  context.fillStyle = BACKGROUND;
  context.fillRect(0, 0, view.width, view.height);
}

const GRID_COLOR = 'rgba(201, 209, 217, 0.55)';
const GRID_HOT_COLOR = 'rgba(242, 142, 43, 0.9)';
/** Grade de cada quadro recebido, calculada uma vez só. */
const grids = new WeakMap<StateFrame, SpatialGrid>();

/**
 * Desenha por cima dos corpos o contorno das células ocupadas da grade do hash espacial do quadro
 * recebido (sem interpolar, como o detector as vê); em laranja, as que têm candidatos a colisão.
 *
 * Fica por cima porque os corpos são desenhados com um raio mínimo na tela e cobririam as células,
 * que medem só 2 × o maior raio real.
 */
export function drawGrid(scene: Scene): void {
  const { context, buffer, camera, view } = scene;
  if (!buffer.current) return;
  const { frame } = buffer.current;
  let grid = grids.get(frame);
  if (!grid) {
    grid = spatialGrid(frame.x, frame.y, frame.r);
    grids.set(frame, grid);
  }
  const side = Math.max(2, grid.cellSize * camera.scale);
  context.lineWidth = 1;
  for (const cell of grid.cells) {
    const [sx, sy] = worldToScreen(camera, view, cell.cx * grid.cellSize, (cell.cy + 1) * grid.cellSize);
    if (sx > view.width || sy > view.height || sx + side < 0 || sy + side < 0) continue;
    context.strokeStyle = cell.hot ? GRID_HOT_COLOR : GRID_COLOR;
    context.strokeRect(sx, sy, side, side);
  }
}

/** Desenha os corpos nas posições interpoladas, pulando os que estão fora da tela. */
export function drawBodies(scene: Scene): void {
  const { context, buffer, camera, view, now } = scene;
  if (!buffer.current) return;
  const { frame } = buffer.current;
  for (let i = 0; i < frame.ids.length; i += 1) {
    const [x, y] = interpolatedPosition(buffer, i, now);
    const [sx, sy] = worldToScreen(camera, view, x, y);
    const radius = screenRadius(frame, i, camera.scale);
    if (sx < -radius || sy < -radius || sx > view.width + radius || sy > view.height + radius) continue;
    const color = colorOf(scene, frame, i);
    context.beginPath();
    context.arc(sx, sy, radius, 0, Math.PI * 2);
    if (kindName(frame.kinds[i]) === 'BLACK_HOLE') {
      context.fillStyle = '#000000';
      context.fill();
      context.lineWidth = 2;
      context.strokeStyle = color === KIND_COLORS.BLACK_HOLE ? BLACK_HOLE_RING : color;
      context.stroke();
    } else {
      context.fillStyle = color;
      context.fill();
    }
  }
}

/**
 * Desenha os rastros por baixo dos corpos, esmaecendo do mais antigo para o mais recente.
 *
 * Os segmentos são agrupados por cor e faixa de opacidade para fazer poucas chamadas de desenho; o
 * rastro do corpo `highlightId` é redesenhado por cima, mais grosso e opaco.
 */
export function drawTrails(scene: Scene, trails: Trails, highlightId: string | null): void {
  const { context, buffer, camera, view, now } = scene;
  if (!buffer.current) return;
  const { frame, indexById } = buffer.current;
  if (frame.ids.length > MAX_TRAIL_BODIES) return;
  const stride = trailStride(frame.ids.length);
  const project = (x: number, y: number) => worldToScreen(camera, view, x, y);
  const paths = new Map<string, Path2D>();
  let highlight: { line: [number, number][]; color: string } | null = null;
  for (const [id, points] of trails.points) {
    const i = indexById.get(id);
    if (i === undefined || points.length < 4) continue;
    const color = colorOf(scene, frame, i);
    const line = trailPolyline(points, interpolatedPosition(buffer, i, now), stride, project);
    if (id === highlightId) highlight = { line, color };
    for (let k = 1; k < line.length; k += 1) {
      const key = `${color}|${bandOf(k, line.length, BAND_ALPHAS.length)}`;
      let path = paths.get(key);
      if (!path) {
        path = new Path2D();
        paths.set(key, path);
      }
      path.moveTo(line[k - 1][0], line[k - 1][1]);
      path.lineTo(line[k][0], line[k][1]);
    }
  }
  context.lineWidth = 1;
  for (const [key, path] of paths) {
    const [color, band] = key.split('|');
    context.globalAlpha = BAND_ALPHAS[Number(band)];
    context.strokeStyle = color;
    context.stroke(path);
  }
  context.globalAlpha = 1;
  if (highlight) strokePolyline(context, highlight.line, highlight.color, 2);
}

function strokePolyline(context: CanvasRenderingContext2D, line: [number, number][], color: string, width: number) {
  context.beginPath();
  line.forEach(([x, y], k) => (k === 0 ? context.moveTo(x, y) : context.lineTo(x, y)));
  context.lineWidth = width;
  context.strokeStyle = color;
  context.stroke();
}

/**
 * Desenha uma órbita prevista: a cônica tracejada em volta do corpo dominante em (cx, cy) e um ponto na
 * menor distância.
 */
export function drawOrbit(scene: Scene, elements: OrbitalElements, cx: number, cy: number, color: string): void {
  const { context, camera, view } = scene;
  const line = conicPoints(elements, cx, cy, ESCAPE_REACH * elements.distance).map(([x, y]) =>
    worldToScreen(camera, view, x, y),
  );
  context.setLineDash([6, 5]);
  strokePolyline(context, line, color, 1.5);
  context.setLineDash([]);
  const [px, py] = worldToScreen(
    camera,
    view,
    cx + elements.periapsis * Math.cos(elements.omega),
    cy + elements.periapsis * Math.sin(elements.omega),
  );
  context.beginPath();
  context.arc(px, py, 3, 0, Math.PI * 2);
  context.fillStyle = color;
  context.fill();
}

/** Anel em volta do corpo selecionado e, se houver corpo dominante, a órbita prevista dele. */
export function drawSelection(scene: Scene, analysis: BodyAnalysis | null): void {
  const { context, buffer, camera, view, now } = scene;
  if (!analysis || !buffer.current) return;
  const { frame } = buffer.current;
  const color = colorOf(scene, frame, analysis.index);
  if (analysis.elements) {
    const [cx, cy] = interpolatedPosition(buffer, analysis.primary, now);
    drawOrbit(scene, analysis.elements, cx, cy, color);
  }
  const [x, y] = interpolatedPosition(buffer, analysis.index, now);
  const [sx, sy] = worldToScreen(camera, view, x, y);
  context.beginPath();
  context.arc(sx, sy, screenRadius(frame, analysis.index, camera.scale) + 5, 0, Math.PI * 2);
  context.lineWidth = 1.5;
  context.strokeStyle = ARROW_COLOR;
  context.stroke();
}

/**
 * Seta do gesto em andamento: sai do ponto de criação (estilingue) ou do corpo empurrado, que é
 * acompanhado enquanto se move.
 */
export function drawGesture(scene: Scene, gesture: Gesture | null): void {
  const { context, buffer, camera, view, now } = scene;
  if (!gesture) return;
  let [ax, ay] = gesture.start;
  const index = gesture.bodyId === undefined ? undefined : buffer.current?.indexById.get(gesture.bodyId);
  context.beginPath();
  if (index !== undefined) {
    const [x, y] = interpolatedPosition(buffer, index, now);
    [ax, ay] = worldToScreen(camera, view, x, y);
    context.arc(ax, ay, 10, 0, Math.PI * 2);
    context.strokeStyle = ARROW_COLOR;
    context.lineWidth = 1.5;
    context.stroke();
  } else {
    context.arc(ax, ay, 5, 0, Math.PI * 2);
    context.fillStyle = ARROW_COLOR;
    context.fill();
  }
  const dx = gesture.end[0] - gesture.start[0];
  const dy = gesture.end[1] - gesture.start[1];
  if (Math.hypot(dx, dy) < MIN_DRAG_PX) return;
  drawArrow(context, ax, ay, ax + dx, ay + dy);
}

function drawArrow(context: CanvasRenderingContext2D, x0: number, y0: number, x1: number, y1: number) {
  const angle = Math.atan2(y1 - y0, x1 - x0);
  const head = 10;
  context.strokeStyle = ARROW_COLOR;
  context.fillStyle = ARROW_COLOR;
  context.lineWidth = 2;
  context.setLineDash([6, 4]);
  context.beginPath();
  context.moveTo(x0, y0);
  context.lineTo(x1, y1);
  context.stroke();
  context.setLineDash([]);
  context.beginPath();
  context.moveTo(x1, y1);
  context.lineTo(x1 - head * Math.cos(angle - 0.4), y1 - head * Math.sin(angle - 0.4));
  context.lineTo(x1 - head * Math.cos(angle + 0.4), y1 - head * Math.sin(angle + 0.4));
  context.closePath();
  context.fill();
}

/**
 * Prévia do estilingue: a órbita que o corpo teria se fosse solto agora, tracejada na cor do tipo, e um
 * rótulo junto da ponta da seta.
 *
 * @param elements órbita em torno do corpo `primary`; nula sem corpo dominante ou em queda radial.
 */
export function drawPreview(
  scene: Scene,
  probe: BodyState,
  primary: number,
  elements: OrbitalElements | null,
  color: string,
  label: string,
  tip: [number, number],
): void {
  const { context, buffer, camera, view, now } = scene;
  if (elements && buffer.current && primary >= 0) {
    const [cx, cy] = interpolatedPosition(buffer, primary, now);
    drawOrbit(scene, elements, cx, cy, color);
  }
  const [sx, sy] = worldToScreen(camera, view, probe.x, probe.y);
  context.beginPath();
  context.arc(sx, sy, 4, 0, Math.PI * 2);
  context.fillStyle = color;
  context.fill();
  context.font = '12px system-ui, sans-serif';
  const width = context.measureText(label).width;
  const x = Math.min(view.width - width - 12, tip[0] + 12);
  const y = Math.max(16, tip[1] - 10);
  context.fillStyle = 'rgb(11 16 32 / 80%)';
  context.fillRect(x - 4, y - 13, width + 8, 18);
  context.fillStyle = ARROW_COLOR;
  context.fillText(label, x, y);
}

/** Barra de escala no canto inferior esquerdo, acima dos controles de câmera. */
export function drawScaleBar(scene: Scene, lengthUnit: string): void {
  const { context, camera, view } = scene;
  const { length, px } = scaleBar(camera.scale, 140);
  const x = 16;
  const y = view.height - 60;
  context.strokeStyle = ARROW_COLOR;
  context.lineWidth = 1.5;
  context.beginPath();
  context.moveTo(x, y - 5);
  context.lineTo(x, y);
  context.lineTo(x + px, y);
  context.lineTo(x + px, y - 5);
  context.stroke();
  context.font = '12px system-ui, sans-serif';
  context.fillStyle = ARROW_COLOR;
  context.fillText(`${formatNumber(length)}${lengthUnit}`, x, y - 9);
}
