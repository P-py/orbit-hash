import { describe, expect, it } from 'vitest';
import { SERIES_WINDOW_MS, addMark, addSample, chartGeometry, emptySeries, niceCeil, recentAverage } from './metrics.ts';

describe('série de métricas', () => {
  it('deve guardar só os últimos 60 s de amostras e marcadores', () => {
    let serie = addMark(emptySeries(), 0, 'left');
    serie = addSample(serie, 500, 30);

    serie = addSample(serie, SERIES_WINDOW_MS + 100, 28);

    expect(serie.samples).toEqual([
      { at: 500, ticksPerSecond: 30 },
      { at: SERIES_WINDOW_MS + 100, ticksPerSecond: 28 },
    ]);
    expect(serie.marks).toEqual([]);
  });

  it('deve arredondar o topo da escala para 1, 2 ou 5 vezes uma potência de 10', () => {
    expect([niceCeil(0), niceCeil(1.3), niceCeil(33), niceCeil(50), niceCeil(51)]).toEqual([1, 2, 50, 50, 100]);
  });

  it('deve pôr o instante atual na borda direita e o de 60 s atrás na esquerda', () => {
    let serie = addSample(emptySeries(), 0, 0);
    serie = addSample(serie, 30_000, 45);
    serie = addMark(serie, 60_000, 'joined');

    const grafico = chartGeometry(serie, 60_000, 300, 100);

    expect(grafico.top).toBe(50);
    expect(grafico.points).toBe('0.0,100.0 150.0,10.0');
    expect(grafico.marks).toEqual([{ x: 300, kind: 'joined' }]);
  });

  it('deve tirar a média das amostras dos últimos 5 s e dar null sem amostras', () => {
    let serie = addSample(emptySeries(), 0, 30);
    for (const [at, tps] of [[7000, 1], [8000, 2], [9000, 1], [10_000, 1]]) serie = addSample(serie, at, tps);

    expect(recentAverage(serie, 10_000)).toBe(1.25);
    expect(recentAverage(serie, 20_000)).toBeNull();
  });
});
