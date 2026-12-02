import { type Camera, createCamera, fit, type Viewport, zoomAt } from '../lib/camera.ts';
import { createFrameBuffer, type FrameBuffer } from '../lib/frames.ts';
import type { BodyAnalysis } from '../lib/orbit.ts';
import { createRateMeter, type RateMeter } from '../lib/sim-rate.ts';
import { createTrails, type Trails } from '../lib/trails.ts';

/**
 * Gesto do botão esquerdo em andamento (estilingue ou empurrão), em pixels da tela.
 *
 * @property bodyId corpo sendo empurrado; ausente no estilingue.
 */
export interface Gesture {
  start: [number, number];
  end: [number, number];
  bodyId?: string;
}

/**
 * Estado que muda a cada quadro (~20 Hz) ou a cada desenho (60 Hz): fica fora do React, que só lê
 * resumos dele algumas vezes por segundo, para a animação não depender de renderizações.
 *
 * @property framed falso até o primeiro enquadramento do universo atual.
 * @property analysis corpo dominante e órbita do corpo selecionado no quadro atual.
 * @property rate último ritmo medido da simulação (tempo simulado por segundo).
 */
export interface Live {
  buffer: FrameBuffer;
  trails: Trails;
  camera: Camera;
  view: Viewport;
  framed: boolean;
  analysis: BodyAnalysis | null;
  gesture: Gesture | null;
  rateMeter: RateMeter;
  rate: number | null;
}

/** Estado vivo único da página. */
export const live: Live = {
  buffer: createFrameBuffer(),
  trails: createTrails(),
  camera: createCamera(),
  view: { width: 0, height: 0 },
  framed: false,
  analysis: null,
  gesture: null,
  rateMeter: createRateMeter(),
  rate: null,
};

/** Enquadra os corpos do quadro atual (tecla F, troca de universo). */
export function reframe(): void {
  const current = live.buffer.current;
  if (!current || live.view.width === 0) return;
  const { frame } = current;
  fit(live.camera, live.view, frame.x, frame.y, frame.m);
  live.framed = true;
}

/** Aproxima (fator maior que 1) ou afasta mantendo o centro da tela. */
export function zoomCenter(factor: number): void {
  zoomAt(live.camera, live.view, factor, live.view.width / 2, live.view.height / 2);
}
