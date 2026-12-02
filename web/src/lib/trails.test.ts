import { describe, expect, it } from 'vitest';
import { frameOf, SUN } from '../test/frames.ts';
import { bandOf, createTrails, MAX_TRAIL_BODIES, MAX_TRAIL_POINTS, recordFrame, trailPolyline, trailStride } from './trails.ts';

describe('rastros', () => {
  it(`deve guardar no máximo ${MAX_TRAIL_POINTS} posições por corpo`, () => {
    const trails = createTrails();

    for (let tick = 1; tick <= MAX_TRAIL_POINTS + 20; tick += 1) recordFrame(trails, frameOf([{ ...SUN, x: tick }], { tick }));

    const points = trails.points.get('sun')!;
    expect(points.length).toBe(MAX_TRAIL_POINTS * 2);
    expect(points.at(-2)).toBe(MAX_TRAIL_POINTS + 20);
  });

  it('deve ignorar o mesmo tick repetido e apagar tudo quando o tick volta', () => {
    const trails = createTrails();
    recordFrame(trails, frameOf([SUN], { tick: 5 }));
    recordFrame(trails, frameOf([SUN], { tick: 5 }));
    expect(trails.points.get('sun')!.length).toBe(2);

    recordFrame(trails, frameOf([{ ...SUN, x: 9 }], { tick: 1 }));

    expect(trails.points.get('sun')).toEqual([9, 0]);
  });

  it('deve apagar o rastro de corpos que sumiram', () => {
    const trails = createTrails();
    recordFrame(trails, frameOf([SUN, { id: 'u-1', kind: 2, x: 1, y: 0, m: 1e-6 }], { tick: 1 }));

    recordFrame(trails, frameOf([SUN], { tick: 2 }));

    expect([...trails.points.keys()]).toEqual(['sun']);
  });

  it(`deve desligar quando há mais de ${MAX_TRAIL_BODIES} corpos`, () => {
    const trails = createTrails();
    recordFrame(trails, frameOf([SUN], { tick: 1 }));
    const muitos = Array.from({ length: MAX_TRAIL_BODIES + 1 }, (_, i) => ({ id: `a${i}`, kind: 4, x: i, y: 0, m: 1 }));

    recordFrame(trails, frameOf(muitos, { tick: 2 }));

    expect(trails.points.size).toBe(0);
  });

  it('deve ir até a penúltima posição, terminar no corpo e pular posições com passo 4', () => {
    const points = [0, 0, 1, 0, 2, 0, 3, 0, 4, 0];

    const line = trailPolyline(points, [3.5, 0], 2, (x, y) => [x * 10, y]);

    expect(line).toEqual([
      [0, 0],
      [10, 0],
      [20, 0],
      [30, 0],
      [35, 0],
    ]);
    expect(trailPolyline(points, [3.5, 0], 4, (x, y) => [x, y])).toEqual([
      [1, 0],
      [3, 0],
      [3.5, 0],
    ]);
  });

  it('deve pular mais pontos e escolher faixas da mais antiga à mais recente', () => {
    expect(trailStride(200)).toBe(2);
    expect(trailStride(201)).toBe(4);
    expect(bandOf(1, 9, 4)).toBe(0);
    expect(bandOf(8, 9, 4)).toBe(3);
  });
});
