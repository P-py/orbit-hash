import { describe, expect, it } from 'vitest';
import { frameOf, SOLAR_G, SUN, type TestBody } from '../test/frames.ts';
import { analyzeBody, analyzeProbe, bodyState, conicPoints, dominantBody, orbitalElements, referenceBody } from './orbit.ts';

const circular = Math.sqrt(SOLAR_G);

function elementsOf(body: TestBody) {
  const frame = frameOf([SUN, body]);
  return orbitalElements(frame.g, bodyState(frame, 1), bodyState(frame, 0));
}

describe('orbitalElements', () => {
  it('deve dar excentricidade zero e período de 1 ano quando a órbita é circular a 1 UA', () => {
    const elements = elementsOf({ id: 'earth', kind: 2, x: 1, y: 0, vy: circular, m: 0 })!;

    expect(elements.e).toBeLessThan(1e-12);
    expect(elements.period).toBeCloseTo(1, 9);
    expect(elements.a).toBeCloseTo(1, 9);
  });

  it('deve achar periélio 1, afélio 3 e a direção do periélio quando a elipse tem e = 0,5', () => {
    const speed = Math.sqrt(SOLAR_G * 1.5);

    const elements = elementsOf({ id: 'p', kind: 2, x: 0, y: 1, vx: -speed, m: 0 })!;

    expect(elements.e).toBeCloseTo(0.5, 9);
    expect(elements.periapsis).toBeCloseTo(1, 9);
    expect(elements.apoapsis).toBeCloseTo(3, 9);
    expect(elements.omega).toBeCloseTo(Math.PI / 2, 9);
  });

  it('deve indicar trajetória aberta e período infinito quando a velocidade passa da de escape', () => {
    const elements = elementsOf({ id: 'h', kind: 4, x: 1, y: 0, vy: Math.sqrt(2 * SOLAR_G) * 1.2, m: 0 })!;

    expect(elements.bound).toBe(false);
    expect(elements.e).toBeGreaterThan(1);
    expect(elements.period).toBe(Infinity);
  });

  it('deve devolver null quando o movimento é radial', () => {
    expect(elementsOf({ id: 'r', kind: 4, x: 1, y: 0, vx: 3, m: 0 })).toBeNull();
  });
});

describe('conicPoints', () => {
  it('deve ficar entre o periélio e o afélio quando a órbita é elíptica', () => {
    const speed = Math.sqrt(SOLAR_G * 1.5);
    const elements = elementsOf({ id: 'p', kind: 2, x: 0, y: 1, vx: -speed, m: 0 })!;

    const distances = conicPoints(elements, 0, 0, 100).map(([x, y]) => Math.hypot(x, y));

    expect(Math.min(...distances)).toBeCloseTo(1, 6);
    expect(Math.max(...distances)).toBeCloseTo(3, 6);
  });

  it('deve cortar o ramo na distância máxima quando a trajetória é de escape', () => {
    const elements = elementsOf({ id: 'h', kind: 4, x: 1, y: 0, vy: Math.sqrt(2 * SOLAR_G) * 1.2, m: 0 })!;

    const distances = conicPoints(elements, 0, 0, 5).map(([x, y]) => Math.hypot(x, y));

    expect(Math.max(...distances)).toBeLessThanOrEqual(5 + 1e-6);
  });

  it('deve cortar o ramo da parábola na distância máxima quando e = 1', () => {
    const elements = elementsOf({ id: 'q', kind: 4, x: 1, y: 0, vy: Math.sqrt(2 * SOLAR_G), m: 0 })!;
    elements.bound = false;
    elements.e = 1;

    const distances = conicPoints(elements, 0, 0, 10).map(([x, y]) => Math.hypot(x, y));

    expect(Math.max(...distances)).toBeLessThanOrEqual(10 + 1e-6);
  });
});

describe('dominantBody e referenceBody', () => {
  const earth: TestBody = { id: 'earth', kind: 2, x: 1, y: 0, vy: circular, m: 3e-6 };
  const moon: TestBody = {
    id: 'moon',
    kind: 3,
    x: 1.00257,
    y: 0,
    vy: circular + Math.sqrt((SOLAR_G * 3e-6) / 0.00257),
    m: 3.7e-8,
  };
  const mars: TestBody = { id: 'mars', kind: 2, x: 1.3, y: 0, vy: Math.sqrt(SOLAR_G / 1.3), m: 3.2e-7 };
  const frame = frameOf([SUN, earth, moon, mars]);

  it('deve escolher a Terra para a Lua e o Sol para a Terra', () => {
    expect(dominantBody(frame, bodyState(frame, 2), 2)).toBe(1);
    expect(dominantBody(frame, bodyState(frame, 1), 1)).toBe(0);
  });

  it('deve escolher o Sol para Marte quando ele está perto da Terra sem estar preso a ela', () => {
    expect(dominantBody(frame, bodyState(frame, 3), 3)).toBe(0);
  });

  it('deve devolver -1 quando nenhum corpo é mais massivo', () => {
    expect(dominantBody(frame, bodyState(frame, 0), 0)).toBe(-1);
    const eight = frameOf(
      [
        { id: 'a', kind: 1, x: -1, y: 0, m: 1 },
        { id: 'b', kind: 1, x: 1, y: 0, m: 1 },
        { id: 'c', kind: 1, x: 0, y: 0, m: 1 },
      ],
      { g: 1 },
    );
    expect(analyzeBody(eight, 2)).toEqual({ index: 2, primary: -1, elements: null });
  });

  it('deve analisar um corpo hipotético que ainda não está no quadro', () => {
    const probe = { x: 2, y: 0, vx: 0, vy: Math.sqrt(SOLAR_G / 2), m: 1e-6 };

    expect(dominantBody(frame, probe)).toBe(0);
  });

  it('deve preferir uma estrela a um corpo mais pesado quando escolhe a referência', () => {
    expect(referenceBody(frameOf([{ ...earth, m: 5 }, SUN]))).toBe(1);
    expect(referenceBody(frameOf([]))).toBe(-1);
  });

  it('deve trazer corpo dominante e elementos quando analisa a Terra', () => {
    const analysis = analyzeBody(frame, 1);

    expect(analysis.primary).toBe(0);
    expect(analysis.elements?.period).toBeCloseTo(1, 4);
  });
});

describe('analyzeProbe', () => {
  it('deve prever a órbita circular de um corpo hipotético em volta do Sol', () => {
    const frame = frameOf([SUN]);

    const preview = analyzeProbe(frame, { x: 4, y: 0, vx: 0, vy: Math.sqrt(SOLAR_G / 4), m: 1e-6 });

    expect(preview.primary).toBe(0);
    expect(preview.elements?.e).toBeLessThan(1e-5);
    expect(preview.elements?.period).toBeCloseTo(8, 4);
  });

  it('deve indicar ausência de corpo dominante quando o corpo hipotético é o mais pesado', () => {
    expect(analyzeProbe(frameOf([SUN]), { x: 1, y: 0, vx: 0, vy: 0, m: 5 })).toEqual({ primary: -1, elements: null });
  });
});
