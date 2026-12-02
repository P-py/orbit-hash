import { describe, expect, it } from 'vitest';
import type { EventMessage } from '../contract/messages.ts';
import { describeEvent, eventCategory, matchesFilter, showsInFeed } from './events.ts';

function event(key: string, data: Record<string, unknown>): EventMessage {
  return { type: 'event', key, tick: 1, data };
}

describe('feed de eventos', () => {
  it('deve descrever comandos aceitos e esmaecer os recusados', () => {
    expect(describeEvent(event('universe.command-applied', { seq: 7, summary: 'Ana criou um planeta', accepted: true }))).toEqual({
      icon: '✋',
      text: '#7 Ana criou um planeta',
      muted: false,
    });
    expect(describeEvent(event('universe.command-applied', { seq: 8, summary: 'x', accepted: false })).muted).toBe(true);
  });

  it('deve mostrar as porcentagens do rebalanceamento e a causa', () => {
    const line = describeEvent(event('cluster.rebalanced', { moved: 35, total: 100, movedIfModulo: 67, cause: 'saída de w1' }));

    expect(line.text).toBe('35% dos corpos mudaram de dono (com hash % N seriam 67%); saída de w1');
  });

  it.each([
    ['cluster.worker-joined', { workerId: 'w1' }, 'w1 entrou no anel'],
    ['cluster.worker-left', { workerId: 'w1', reason: 'heartbeat expirado' }, 'w1 saiu (heartbeat expirado)'],
    ['cluster.worker-left', { workerId: 'w2', reason: 'falha em ComputeForces: DEADLINE_EXCEEDED' }, 'w2 saiu (prazo de cálculo estourado)'],
    ['universe.scenario-loaded', { scenarioId: 'vazio', bodyCount: 0 }, 'cenário vazio carregado (0 corpos)'],
    ['universe.restored', { restoredTick: 100, lostTicks: 0 }, 'restaurado do tick 100'],
    ['universe.collision', { bodyA: 'a', bodyB: 'b' }, 'colisão: a e b'],
    ['universe.escape', { bodyId: 'a' }, 'a escapou do sistema'],
    ['universe.orbit', { bodyId: 'a', orbitNumber: 2 }, 'a completou a órbita 2'],
    ['algo.novo', {}, 'algo.novo'],
  ])('deve descrever %s', (key, data, text) => {
    expect(describeEvent(event(key, data)).text).toBe(text);
  });

});

describe('filtro do feed', () => {
  const meu = event('universe.command-applied', { issuedBy: 'Ana', accepted: true });
  const alheio = event('universe.command-applied', { issuedBy: 'Bia', accepted: true });
  const saida = event('cluster.worker-left', { workerId: 'w1' });
  const carga = event('universe.scenario-loaded', { scenarioId: 'vazio' });

  it('deve classificar comandos, cluster e universo', () => {
    expect(eventCategory(meu.key)).toBe('commands');
    expect(eventCategory(saida.key)).toBe('cluster');
    expect(eventCategory(carga.key)).toBe('universe');
  });

  it('deve mostrar só a categoria escolhida', () => {
    expect([meu, saida, carga].filter((e) => matchesFilter(e, 'all', false, 'Ana'))).toHaveLength(3);
    expect([meu, saida, carga].filter((e) => matchesFilter(e, 'cluster', false, 'Ana'))).toEqual([saida]);
  });

  it('deve mostrar só os comandos do próprio apelido quando pedido', () => {
    expect([meu, alheio, saida].filter((e) => matchesFilter(e, 'all', true, 'Ana'))).toEqual([meu]);
  });
});

describe('showsInFeed', () => {
  it('deve deixar só os checkpoints fora do feed', () => {
    expect(showsInFeed('universe.checkpoint-saved')).toBe(false);
    expect(showsInFeed('universe.restored')).toBe(true);
    expect(showsInFeed('cluster.worker-left')).toBe(true);
  });
});
