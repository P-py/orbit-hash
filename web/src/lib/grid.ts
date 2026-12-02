/** Menor lado de célula, igual ao do `SpatialHashGrid` do detector. */
const MIN_CELL_SIZE = 1e-6;

/**
 * Célula ocupada da grade do hash espacial.
 *
 * @property hot tem um corpo com candidato a colisão: outro corpo na mesma célula ou numa vizinha.
 */
export interface GridCell {
  cx: number;
  cy: number;
  hot: boolean;
}

/** Células ocupadas da grade de um quadro e o lado delas, em unidades do mundo. */
export interface SpatialGrid {
  cellSize: number;
  cells: GridCell[];
}

/** Lado da célula usado pelo detector de colisões: 2 × o maior raio do quadro. */
export function cellSizeFor(radii: number[]): number {
  let largest = 0;
  for (const radius of radii) largest = Math.max(largest, radius);
  return Math.max(2 * largest, MIN_CELL_SIZE);
}

/** Indexa os corpos como o detector faz e devolve só as células ocupadas. */
export function spatialGrid(xs: number[], ys: number[], radii: number[]): SpatialGrid {
  const cellSize = cellSizeFor(radii);
  const counts = new Map<string, { cx: number; cy: number; count: number }>();
  for (let i = 0; i < xs.length; i += 1) {
    const cx = Math.floor(xs[i] / cellSize);
    const cy = Math.floor(ys[i] / cellSize);
    const key = `${cx},${cy}`;
    const cell = counts.get(key);
    if (cell) cell.count += 1;
    else counts.set(key, { cx, cy, count: 1 });
  }
  const cells = [...counts.values()].map(({ cx, cy, count }) => ({ cx, cy, hot: count > 1 || hasNeighbor(counts, cx, cy) }));
  return { cellSize, cells };
}

function hasNeighbor(counts: Map<string, unknown>, cx: number, cy: number): boolean {
  for (let dx = -1; dx <= 1; dx += 1) {
    for (let dy = -1; dy <= 1; dy += 1) {
      if ((dx !== 0 || dy !== 0) && counts.has(`${cx + dx},${cy + dy}`)) return true;
    }
  }
  return false;
}
