import type { StateFrame } from '../contract/messages.ts';
import { type Camera, type Viewport, worldToScreen } from './camera.ts';
import { type FrameBuffer, interpolatedPosition } from './frames.ts';
import { kindName, MIN_RADIUS_PX } from './palette.ts';

/** Distância máxima, em pixels, entre o ponteiro e a borda de um corpo para escolhê-lo. */
const PICK_TOLERANCE_PX = 8;

/** Raio de um corpo na tela: o raio real na escala atual, com um mínimo por tipo para continuar visível. */
export function screenRadius(frame: StateFrame, i: number, scale: number): number {
  return Math.max(MIN_RADIUS_PX[kindName(frame.kinds[i])], frame.r[i] * scale);
}

/**
 * Corpo sob o ponteiro: o mais próximo cuja borda na tela está a até [PICK_TOLERANCE_PX] pixels.
 *
 * @param now instante do desenho, para usar as mesmas posições interpoladas que estão na tela.
 * @returns índice no quadro atual, ou -1.
 */
export function bodyAt(buffer: FrameBuffer, camera: Camera, view: Viewport, sx: number, sy: number, now: number): number {
  if (!buffer.current) return -1;
  const { frame } = buffer.current;
  let best = -1;
  let bestGap = PICK_TOLERANCE_PX;
  for (let i = 0; i < frame.ids.length; i += 1) {
    const [x, y] = interpolatedPosition(buffer, i, now);
    const [bx, by] = worldToScreen(camera, view, x, y);
    const gap = Math.hypot(bx - sx, by - sy) - screenRadius(frame, i, camera.scale);
    if (gap <= bestGap) {
      best = i;
      bestGap = gap;
    }
  }
  return best;
}
