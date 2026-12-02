import { Box, Paper, Text } from '@mantine/core';
import { type PointerEvent, useEffect, useRef, useState, type WheelEvent } from 'react';
import {
  clearCanvas,
  drawBodies,
  drawGrid,
  drawGesture,
  drawPreview,
  drawScaleBar,
  drawSelection,
  drawTrails,
  type Scene,
} from '../canvas/draw.ts';
import { formatNumber } from '../lib/format.ts';
import { interpolatedPosition } from '../lib/frames.ts';
import { previewLabel, unitsFor } from '../lib/body-info.ts';
import { analyzeProbe } from '../lib/orbit.ts';
import { KIND_COLORS, KIND_LABELS, kindName } from '../lib/palette.ts';
import { pan, zoomAt } from '../lib/camera.ts';
import { bodyAt } from '../lib/picking.ts';
import { impulseCommand, spawnCommand, spawnProbe, TOOLS } from '../lib/slingshot.ts';
import { notify, selectBody, send } from '../services/session.ts';
import { live, reframe } from '../state/live.ts';
import { useUi } from '../state/ui.ts';

/** Passo de zoom da roda: menor que o dos botões, porque um giro da roda gera vários eventos. */
const WHEEL_ZOOM_STEP = 1.15;

function drawSlingshotPreview(scene: Scene) {
  const gesture = live.gesture;
  const current = live.buffer.current;
  const { toolId, slider, scenarioId } = useUi.getState();
  const tool = TOOLS[toolId];
  if (!gesture || gesture.bodyId !== undefined || !current || !tool.kind || !tool.massRange) return;
  const { frame } = current;
  const probe = spawnProbe(frame, live.camera, live.view, tool.massRange, slider, gesture.start, gesture.end);
  const { primary, elements } = analyzeProbe(frame, probe);
  const label = previewLabel(primary < 0 ? null : frame.ids[primary], elements, unitsFor(scenarioId));
  drawPreview(scene, probe, primary, elements, KIND_COLORS[tool.kind], label, gesture.end);
}

function followBody(now: number) {
  const { followId } = useUi.getState();
  const index = followId === null ? undefined : live.buffer.current?.indexById.get(followId);
  if (index === undefined) return;
  [live.camera.cx, live.camera.cy] = interpolatedPosition(live.buffer, index, now);
}

function drawScene(context: CanvasRenderingContext2D, now: number) {
  followBody(now);
  const { trailsEnabled, gridEnabled, selectedId, scenarioId, colorByWorker } = useUi.getState();
  const scene: Scene = { context, buffer: live.buffer, camera: live.camera, view: live.view, now, colorByWorker };
  clearCanvas(scene);
  if (trailsEnabled) drawTrails(scene, live.trails, selectedId);
  drawBodies(scene);
  if (gridEnabled) drawGrid(scene);
  drawSelection(scene, live.analysis);
  drawSlingshotPreview(scene);
  drawGesture(scene, live.gesture);
  drawScaleBar(scene, unitsFor(scenarioId).length);
}

function pointerPosition(event: PointerEvent<HTMLCanvasElement>): [number, number] {
  return [event.nativeEvent.offsetX, event.nativeEvent.offsetY];
}

/** Começa um gesto do botão esquerdo conforme a ferramenta; devolve verdadeiro se o gesto continua. */
function startGesture(position: [number, number]): boolean {
  const current = live.buffer.current;
  if (!current) return false;
  const { toolId } = useUi.getState();
  if (toolId === 'SELECT' || toolId === 'PUSH') {
    const index = bodyAt(live.buffer, live.camera, live.view, position[0], position[1], performance.now());
    if (toolId === 'SELECT') {
      selectBody(index < 0 ? null : current.frame.ids[index]);
      return false;
    }
    if (index < 0) {
      notify('Clique sobre um corpo para empurrá-lo');
      return false;
    }
    live.gesture = { start: position, end: position, bodyId: current.frame.ids[index] };
    return true;
  }
  live.gesture = { start: position, end: position };
  return true;
}

/** Termina o gesto: envia o empurrão ou cria o corpo. */
function finishGesture(end: [number, number]) {
  const gesture = live.gesture;
  live.gesture = null;
  const current = live.buffer.current;
  if (!gesture || !current) return;
  const { toolId, slider } = useUi.getState();
  const tool = TOOLS[toolId];
  if (gesture.bodyId !== undefined) {
    const index = current.indexById.get(gesture.bodyId);
    const command = index === undefined ? null : impulseCommand(current.frame, live.camera, index, gesture.start, end);
    if (command) send(command);
  } else if (tool.kind && tool.massRange) {
    send(spawnCommand(tool.kind, spawnProbe(current.frame, live.camera, live.view, tool.massRange, slider, gesture.start, end)));
  }
}

/** Dica do corpo sob o ponteiro, em pixels do canvas. */
interface Hover {
  text: string;
  x: number;
  y: number;
}

function hoverAt(position: [number, number]): Hover | null {
  const current = live.buffer.current;
  if (!current) return null;
  const index = bodyAt(live.buffer, live.camera, live.view, position[0], position[1], performance.now());
  if (index < 0) return null;
  const { frame } = current;
  const units = unitsFor(useUi.getState().scenarioId);
  const text = `${frame.ids[index]} · ${KIND_LABELS[kindName(frame.kinds[index])]} · ${formatNumber(frame.m[index])}${units.mass}`;
  return { text, x: position[0], y: position[1] };
}

/**
 * Canvas do universo: desenha a 60 Hz a partir do estado vivo e transforma os gestos em comandos.
 *
 * Botão esquerdo: ferramenta atual; roda: zoom no ponteiro; botão direito ou do meio: mover a câmera.
 */
export function UniverseCanvas() {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const panFrom = useRef<[number, number] | null>(null);
  const toolId = useUi((state) => state.toolId);
  const [hover, setHover] = useState<Hover | null>(null);

  useEffect(() => {
    const canvas = canvasRef.current!;
    const context = canvas.getContext('2d')!;
    const resize = () => {
      const ratio = window.devicePixelRatio || 1;
      const width = canvas.clientWidth;
      const height = canvas.clientHeight;
      canvas.width = Math.round(width * ratio);
      canvas.height = Math.round(height * ratio);
      context.setTransform(ratio, 0, 0, ratio, 0, 0);
      live.view = { width, height };
      if (!live.framed) reframe();
    };
    const observer = new ResizeObserver(resize);
    observer.observe(canvas);
    resize();
    let frameId = 0;
    const loop = (now: number) => {
      drawScene(context, now);
      frameId = requestAnimationFrame(loop);
    };
    frameId = requestAnimationFrame(loop);
    return () => {
      observer.disconnect();
      cancelAnimationFrame(frameId);
    };
  }, []);

  function onPointerDown(event: PointerEvent<HTMLCanvasElement>) {
    if (event.button === 0) {
      if (startGesture(pointerPosition(event))) event.currentTarget.setPointerCapture(event.pointerId);
    } else if (event.button === 1 || event.button === 2) {
      panFrom.current = [event.clientX, event.clientY];
      event.currentTarget.setPointerCapture(event.pointerId);
    }
  }

  function onPointerMove(event: PointerEvent<HTMLCanvasElement>) {
    if (live.gesture) live.gesture.end = pointerPosition(event);
    if (panFrom.current) {
      if (useUi.getState().followId !== null) useUi.getState().setFollow(null);
      pan(live.camera, event.clientX - panFrom.current[0], event.clientY - panFrom.current[1]);
      panFrom.current = [event.clientX, event.clientY];
    }
    setHover(live.gesture || panFrom.current ? null : hoverAt(pointerPosition(event)));
  }

  function onPointerUp(event: PointerEvent<HTMLCanvasElement>) {
    if (event.button === 0) finishGesture(pointerPosition(event));
    else panFrom.current = null;
  }

  function onWheel(event: WheelEvent<HTMLCanvasElement>) {
    const factor = event.deltaY < 0 ? WHEEL_ZOOM_STEP : 1 / WHEEL_ZOOM_STEP;
    zoomAt(live.camera, live.view, factor, event.nativeEvent.offsetX, event.nativeEvent.offsetY);
  }

  return (
    <Box pos="absolute" inset={0}>
      <canvas
        ref={canvasRef}
        aria-label="Universo simulado"
        style={{ display: 'block', width: '100%', height: '100%', cursor: toolId === 'SELECT' ? 'default' : 'crosshair' }}
        onPointerDown={onPointerDown}
        onPointerMove={onPointerMove}
        onPointerUp={onPointerUp}
        onPointerCancel={() => {
          live.gesture = null;
          panFrom.current = null;
        }}
        onWheel={onWheel}
        onPointerLeave={() => setHover(null)}
        onContextMenu={(event) => event.preventDefault()}
      />
      {hover && (
        <Paper
          pos="absolute"
          left={hover.x + 14}
          top={hover.y + 14}
          px={8}
          py={4}
          withBorder
          shadow="sm"
          style={{ pointerEvents: 'none', whiteSpace: 'nowrap', zIndex: 6 }}
        >
          <Text size="xs">{hover.text}</Text>
        </Paper>
      )}
      <Text pos="absolute" right={12} bottom={8} size="xs" c="dimmed" style={{ pointerEvents: 'none' }}>
        Roda: zoom · botão direito ou do meio: mover · Ctrl K: buscar · ?: ajuda e atalhos
      </Text>
    </Box>
  );
}
