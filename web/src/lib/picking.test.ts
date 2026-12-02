import { describe, expect, it } from 'vitest';
import { frameOf, SUN } from '../test/frames.ts';
import { acceptFrame, createFrameBuffer } from './frames.ts';
import { bodyAt, screenRadius } from './picking.ts';

const view = { width: 800, height: 600 };
const camera = { cx: 0, cy: 0, scale: 100 };

describe('escolha de corpo', () => {
  const frame = frameOf([SUN, { id: 'earth', kind: 2, x: 1, y: 0, m: 3e-6, r: 0.001 }]);
  const buffer = createFrameBuffer();
  acceptFrame(buffer, frame, 0);

  it('deve usar o raio real ou o mínimo do tipo', () => {
    expect(screenRadius(frame, 0, camera.scale)).toBe(8);
    expect(screenRadius(frame, 1, camera.scale)).toBe(3);
  });

  it('deve achar o corpo sob o ponteiro com tolerância e nada longe dos corpos', () => {
    expect(bodyAt(buffer, camera, view, 400, 300, 0)).toBe(0);
    expect(bodyAt(buffer, camera, view, 510, 300, 0)).toBe(1);
    expect(bodyAt(buffer, camera, view, 700, 100, 0)).toBe(-1);
    expect(bodyAt(createFrameBuffer(), camera, view, 400, 300, 0)).toBe(-1);
  });
});
