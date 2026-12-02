import { describe, expect, it } from 'vitest';
import { arcPath, polar, rebalanceText, ringArcs } from './ring.ts';

describe('anel de hash', () => {
  it('deve juntar nós vizinhos do mesmo worker em um trecho que vai do nó anterior até o último', () => {
    const anel = [
      { workerId: 'b', angle: 0.5 },
      { workerId: 'a', angle: 0.1 },
      { workerId: 'a', angle: 0.3 },
      { workerId: 'b', angle: 0.7 },
      { workerId: 'c', angle: 0.75 },
    ];

    expect(ringArcs(anel)).toEqual([
      { workerId: 'a', start: -0.25, end: 0.3 },
      { workerId: 'b', start: 0.3, end: 0.7 },
      { workerId: 'c', start: 0.7, end: 0.75 },
    ]);
  });

  it('deve unir o trecho que cruza o topo quando o primeiro e o último nó são do mesmo worker', () => {
    const anel = [
      { workerId: 'a', angle: 0.2 },
      { workerId: 'b', angle: 0.6 },
      { workerId: 'a', angle: 0.8 },
    ];

    const trechos = ringArcs(anel);

    expect(trechos.map((t) => t.workerId)).toEqual(['a', 'b']);
    expect(trechos[0].start).toBeCloseTo(-0.4, 9);
    expect(trechos[0].end).toBe(0.2);
  });

  it('deve dar o anel inteiro a um worker sozinho e nada sem nós', () => {
    expect(ringArcs([{ workerId: 'a', angle: 0.25 }])).toEqual([{ workerId: 'a', start: -0.75, end: 0.25 }]);
    expect(ringArcs([])).toEqual([]);
  });

  it('deve medir as voltas a partir do topo no sentido horário', () => {
    const [x, y] = polar(50, 50, 10, 0.25);

    expect(x).toBeCloseTo(60, 9);
    expect(y).toBeCloseTo(50, 9);
  });

  it('deve desenhar meia coroa com o arco curto e quase uma volta com o arco longo', () => {
    expect(arcPath(50, 50, 40, 30, 0, 0.5)).toBe('M50.00 10.00 A40 40 0 0 1 50.00 90.00 L50.00 80.00 A30 30 0 0 0 50.00 20.00 Z');
    expect(arcPath(50, 50, 40, 30, -0.75, 0.25)).toContain('A40 40 0 1 1');
  });

  it('deve comparar o rebalanceamento com o módulo em porcentagem', () => {
    expect(rebalanceText(38, 159, 119)).toBe('24% dos corpos mudaram de dono (com hash % N seriam 75%)');
    expect(rebalanceText(0, 0, 0)).toBe('0% dos corpos mudaram de dono (com hash % N seriam 0%)');
  });
});
