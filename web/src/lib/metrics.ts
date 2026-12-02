/** Janela do gráfico de ticks por segundo. */
export const SERIES_WINDOW_MS = 60_000;

/** Marcador vertical do gráfico: entrada ou saída de um worker. */
export type MarkKind = 'joined' | 'left';

/** Ticks por segundo e eventos de cluster dos últimos 60 s, com o instante de chegada (`performance.now()`). */
export interface MetricsSeries {
  samples: { at: number; ticksPerSecond: number }[];
  marks: { at: number; kind: MarkKind }[];
}

/** Série vazia. */
export function emptySeries(): MetricsSeries {
  return { samples: [], marks: [] };
}

function trim<T extends { at: number }>(items: T[], now: number): T[] {
  return items.filter((item) => now - item.at <= SERIES_WINDOW_MS);
}

/** Acrescenta uma amostra e descarta o que saiu da janela. */
export function addSample(series: MetricsSeries, at: number, ticksPerSecond: number): MetricsSeries {
  return { samples: trim([...series.samples, { at, ticksPerSecond }], at), marks: trim(series.marks, at) };
}

/** Acrescenta um marcador de evento de cluster e descarta o que saiu da janela. */
export function addMark(series: MetricsSeries, at: number, kind: MarkKind): MetricsSeries {
  return { samples: trim(series.samples, at), marks: trim([...series.marks, { at, kind }], at) };
}

/** Menor valor 1, 2 ou 5 × 10ⁿ que cobre [value] (no mínimo 1). */
export function niceCeil(value: number): number {
  if (value <= 1) return 1;
  const power = 10 ** Math.floor(Math.log10(value));
  const step = [1, 2, 5, 10].find((factor) => factor * power >= value) ?? 10;
  return step * power;
}

/**
 * Geometria do gráfico num retângulo [width] × [height]: o instante [now] fica na borda direita e 60 s
 * atrás na esquerda.
 *
 * @returns pontos da linha no formato do atributo `points` do SVG, posição x de cada marcador e o topo da
 *   escala vertical (ticks por segundo).
 */
export function chartGeometry(series: MetricsSeries, now: number, width: number, height: number) {
  const top = niceCeil(Math.max(0, ...series.samples.map((sample) => sample.ticksPerSecond)) * 1.1);
  const x = (at: number) => width * (1 - (now - at) / SERIES_WINDOW_MS);
  const y = (tps: number) => height * (1 - tps / top);
  const points = series.samples.map((sample) => `${x(sample.at).toFixed(1)},${y(sample.ticksPerSecond).toFixed(1)}`).join(' ');
  const marks = series.marks.map((mark) => ({ x: x(mark.at), kind: mark.kind }));
  return { points, marks, top };
}

/**
 * Média dos ticks por segundo nos últimos [windowMs]. Cada amostra cobre cerca de 1 s; com ticks lentos
 * ela vale 1 ou 2 conforme a janela pegou um ou dois ticks, e a média mostra o ritmo real.
 *
 * @returns `null` sem amostras na janela.
 */
export function recentAverage(series: MetricsSeries, now: number, windowMs = 5000): number | null {
  const recent = series.samples.filter((sample) => now - sample.at <= windowMs);
  if (recent.length === 0) return null;
  return recent.reduce((total, sample) => total + sample.ticksPerSecond, 0) / recent.length;
}
