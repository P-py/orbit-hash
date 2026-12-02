import { describe, expect, it } from 'vitest';
import { createRateMeter, sampleRate } from './sim-rate.ts';

describe('ritmo da simulação', () => {
  it('deve dar null até juntar 1 s de amostras e depois o tempo simulado por segundo', () => {
    const meter = createRateMeter();

    expect(sampleRate(meter, 0, 0)).toBeNull();
    expect(sampleRate(meter, 0.5, 500)).toBeNull();
    expect(sampleRate(meter, 2, 2000)).toBe(1);
  });

  it('deve usar só os últimos 5 s', () => {
    const meter = createRateMeter();
    for (let t = 0; t <= 10_000; t += 1000) sampleRate(meter, t < 5000 ? 0 : (t - 5000) / 1000, t);

    expect(meter.samples[0][0]).toBe(5000);
    expect(sampleRate(meter, 6.2, 11_000)).toBeCloseTo(1.04, 9);
  });

  it('deve recomeçar quando o tempo simulado volta', () => {
    const meter = createRateMeter();
    sampleRate(meter, 50, 0);
    sampleRate(meter, 51, 1000);

    expect(sampleRate(meter, 0, 2000)).toBeNull();
    expect(meter.samples).toEqual([[2000, 0]]);
  });
});
