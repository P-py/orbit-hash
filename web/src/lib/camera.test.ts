import { describe, expect, it } from 'vitest';
import { createCamera, fit, pan, scaleBar, screenToWorld, worldToScreen, zoomAt } from './camera.ts';

const view = { width: 800, height: 600 };

describe('câmera', () => {
  it('deve converter ida e volta entre mundo e tela com o eixo y para cima', () => {
    const camera = { cx: 2, cy: -1, scale: 50 };

    const [sx, sy] = worldToScreen(camera, view, 3, 0);

    expect([sx, sy]).toEqual([450, 250]);
    expect(screenToWorld(camera, view, sx, sy)).toEqual([3, 0]);
  });

  it('deve manter fixo o ponto sob o ponteiro quando aplica zoom', () => {
    const camera = createCamera();
    const antes = screenToWorld(camera, view, 600, 100);

    zoomAt(camera, view, 2, 600, 100);

    expect(camera.scale).toBe(200);
    const depois = screenToWorld(camera, view, 600, 100);
    expect(depois[0]).toBeCloseTo(antes[0], 12);
    expect(depois[1]).toBeCloseTo(antes[1], 12);
  });

  it('deve deslocar o mundo junto com o arraste', () => {
    const camera = createCamera();

    pan(camera, 100, 50);

    expect(camera).toEqual({ cx: -1, cy: 0.5, scale: 100 });
  });

  it('deve centralizar no centro de massa e caber o corpo mais distante quando enquadra', () => {
    const camera = createCamera();

    fit(camera, view, [0, 10], [0, 0], [9, 1]);

    expect(camera.cx).toBeCloseTo(1, 12);
    expect(camera.cy).toBe(0);
    expect(camera.scale).toBeCloseTo((800 * 0.8) / 18, 9);
  });

  it('deve voltar à câmera inicial quando enquadra um universo vazio', () => {
    const camera = { cx: 5, cy: 5, scale: 3 };

    fit(camera, view, [], [], []);

    expect(camera).toEqual(createCamera());
  });
});

describe('scaleBar', () => {
  it('deve escolher 1, 2 ou 5 vezes uma potência de 10 que caiba na largura', () => {
    expect(scaleBar(100, 120)).toEqual({ length: 1, px: 100 });
    expect(scaleBar(10, 120)).toEqual({ length: 10, px: 100 });
    expect(scaleBar(50, 120)).toEqual({ length: 2, px: 100 });
    expect(scaleBar(0.4, 120)).toEqual({ length: 200, px: 80 });
  });

  it('deve funcionar com zoom muito aproximado', () => {
    const bar = scaleBar(1e6, 120);

    expect(bar.length).toBeCloseTo(1e-4, 12);
    expect(bar.px).toBeCloseTo(100, 6);
  });
});
