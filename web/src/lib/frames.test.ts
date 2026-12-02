import { describe, expect, it } from 'vitest';
import { frameOf, SUN } from '../test/frames.ts';
import { acceptFrame, createFrameBuffer, interpolatedPosition } from './frames.ts';

describe('frames', () => {
  it('deve interpolar entre o quadro anterior e o atual ao longo do intervalo entre eles', () => {
    const buffer = createFrameBuffer();
    acceptFrame(buffer, frameOf([{ ...SUN, x: 0 }], { tick: 1 }), 1000);
    acceptFrame(buffer, frameOf([{ ...SUN, x: 10 }], { tick: 2 }), 1050);

    expect(interpolatedPosition(buffer, 0, 1050)).toEqual([0, 0]);
    expect(interpolatedPosition(buffer, 0, 1075)).toEqual([5, 0]);
    expect(interpolatedPosition(buffer, 0, 2000)).toEqual([10, 0]);
  });

  it('deve usar a posição atual quando o corpo é novo ou não há quadro anterior', () => {
    const buffer = createFrameBuffer();
    acceptFrame(buffer, frameOf([SUN], { tick: 1 }), 0);
    expect(interpolatedPosition(buffer, 0, 10)).toEqual([0, 0]);

    acceptFrame(buffer, frameOf([SUN, { id: 'u-1', kind: 2, x: 4, y: 2, m: 1e-6 }], { tick: 2 }), 50);

    expect(interpolatedPosition(buffer, 1, 60)).toEqual([4, 2]);
  });

  it('deve usar a posição atual quando dois quadros chegam no mesmo instante', () => {
    const buffer = createFrameBuffer();
    acceptFrame(buffer, frameOf([{ ...SUN, x: 0 }], { tick: 1 }), 100);
    acceptFrame(buffer, frameOf([{ ...SUN, x: 8 }], { tick: 2 }), 100);

    expect(interpolatedPosition(buffer, 0, 100)).toEqual([8, 0]);
  });

  it('deve descartar o quadro anterior e avisar quando o tick volta', () => {
    const buffer = createFrameBuffer();
    expect(acceptFrame(buffer, frameOf([SUN], { tick: 500 }), 0)).toBe(false);

    const trocou = acceptFrame(buffer, frameOf([{ ...SUN, x: 3 }], { tick: 2 }), 50);

    expect(trocou).toBe(true);
    expect(buffer.previous).toBeNull();
    expect(interpolatedPosition(buffer, 0, 60)).toEqual([3, 0]);
  });
});
