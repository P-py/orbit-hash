import { describe, expect, it } from 'vitest';
import { frameOf, SOLAR_G, SUN } from '../test/frames.ts';
import { clampLength, dragVelocity, impulseCommand, massFor, spawnCommand, spawnProbe, toolHelp, TOOLS } from './slingshot.ts';

const view = { width: 800, height: 600 };
const camera = { cx: 0, cy: 0, scale: 100 };

describe('estilingue', () => {
  it('deve interpolar a massa em escala logarítmica dentro da faixa', () => {
    const faixa = TOOLS.PLANET.massRange!;

    expect(massFor(faixa, 0, 1)).toBeCloseTo(1e-6, 15);
    expect(massFor(faixa, 0.5, 1)).toBeCloseTo(1e-4, 12);
    expect(massFor(faixa, 2, 2)).toBeCloseTo(2e-2, 12);
  });

  it('deve transformar a seta em velocidade com o y do mundo para cima e ignorar arrastes curtos', () => {
    expect(dragVelocity([0, 0], [100, 0], 3)).toEqual([3, -0]);
    expect(dragVelocity([0, 0], [0, -50], 2)).toEqual([0, 1]);
    expect(dragVelocity([0, 0], [2, 2], 5)).toEqual([0, 0]);
  });

  it('deve limitar o módulo sem mudar a direção', () => {
    expect(clampLength([3, 4], 10)).toEqual([3, 4]);
    expect(clampLength([30, 40], 5)).toEqual([3, 4]);
  });

  it('deve dar velocidade de órbita circular quando a seta tem 100 px perpendicular ao Sol', () => {
    const frame = frameOf([SUN]);

    const probe = spawnProbe(frame, camera, view, TOOLS.PLANET.massRange!, 0, [500, 300], [500, 200]);

    expect(probe.x).toBeCloseTo(1, 12);
    expect(probe.y).toBeCloseTo(0, 12);
    expect(probe.vy).toBeCloseTo(Math.sqrt(SOLAR_G), 9);
    expect(probe.m).toBeCloseTo(1e-6, 15);
  });

  it('deve usar 100 px de tela por unidade de tempo quando o universo está vazio', () => {
    const probe = spawnProbe(frameOf([]), camera, view, TOOLS.STAR.massRange!, 1, [400, 300], [600, 300]);

    expect(probe.vx).toBeCloseTo(2, 12);
    expect(probe.m).toBeCloseTo(1, 12);
  });

  it('deve montar o comando spawn com o tipo e o corpo hipotético', () => {
    expect(spawnCommand('STAR', { x: 1, y: 2, vx: 3, vy: 4, m: 0.5 })).toEqual({
      type: 'spawn',
      kind: 'STAR',
      mass: 0.5,
      x: 1,
      y: 2,
      vx: 3,
      vy: 4,
    });
  });

  it('deve limitar o empurrão e ignorar arraste curto', () => {
    const frame = frameOf([SUN, { id: 'earth', kind: 2, x: 1, y: 0, m: 3e-6 }]);

    const forte = impulseCommand(frame, camera, 1, [0, 0], [100_000, 0]);
    const curto = impulseCommand(frame, camera, 1, [0, 0], [1, 1]);

    expect(forte).toMatchObject({ type: 'impulse', bodyId: 'earth' });
    expect(forte && forte.type === 'impulse' && Math.hypot(forte.dvx, forte.dvy)).toBeCloseTo(50, 9);
    expect(curto).toBeNull();
  });

  it('deve explicar o estilingue para todas as ferramentas de criação', () => {
    expect(toolHelp('PLANET')).toBe(toolHelp('BLACK_HOLE'));
    expect(toolHelp('PUSH')).toContain('empurrão');
    expect(toolHelp('SELECT')).toContain('órbita prevista');
  });
});
