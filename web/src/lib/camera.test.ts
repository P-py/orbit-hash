import { describe, expect, it } from 'vitest';
import { createCamera, fit, pan, screenToWorld, worldToScreen, zoomAt } from './camera.ts';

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
