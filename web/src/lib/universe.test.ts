import { describe, expect, it } from 'vitest';
import { nextDelay } from './reconnect.ts';
import { pauseButtonFor } from './universe.ts';

describe('controles do universo', () => {
  it('deve oferecer retomar quando pausado, pausar quando rodando e nada nos demais casos', () => {
    expect(pauseButtonFor('PAUSED')).toEqual({ label: 'Retomar', action: 'resume' });
    expect(pauseButtonFor('RUNNING')).toEqual({ label: 'Pausar', action: 'pause' });
    expect(pauseButtonFor('WAITING_FOR_WORKERS').action).toBeNull();
    expect(pauseButtonFor(null).action).toBeNull();
  });

  it('deve dobrar a espera de reconexão até 5 s', () => {
    expect(nextDelay(500)).toBe(1000);
    expect(nextDelay(4000)).toBe(5000);
    expect(nextDelay(5000)).toBe(5000);
  });
});
