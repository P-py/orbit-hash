import { describe, expect, it } from 'vitest';
import { cellSizeFor, spatialGrid } from './grid.ts';

describe('spatialGrid', () => {
  it('deve usar 2 × o maior raio como lado e marcar só as células com candidatos', () => {
    const grid = spatialGrid([0.05, 0.15, 0.25, 5], [0.05, 0.05, 0.25, 5], [0.05, 0.1, 0.05, 0.02]);

    expect(grid.cellSize).toBe(0.2);
    expect(grid.cells).toEqual([
      { cx: 0, cy: 0, hot: true },
      { cx: 1, cy: 1, hot: true },
      { cx: 25, cy: 25, hot: false },
    ]);
  });

  it('deve tratar coordenadas negativas e quadros sem corpos', () => {
    expect(spatialGrid([-0.1, 0.1], [0, 0], [0.1, 0.1]).cells).toEqual([
      { cx: -1, cy: 0, hot: true },
      { cx: 0, cy: 0, hot: true },
    ]);
    expect(spatialGrid([], [], [])).toEqual({ cellSize: 1e-6, cells: [] });
    expect(cellSizeFor([0, 0])).toBe(1e-6);
  });
});
