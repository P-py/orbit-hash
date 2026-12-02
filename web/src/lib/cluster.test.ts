import { describe, expect, it } from 'vitest';
import type { ClusterView, WorkerView } from '../contract/messages.ts';
import {
  DEPARTED_VISIBLE_MS,
  applyView,
  departureReason,
  emptyCluster,
  recordDeparture,
  shortWorkerId,
  visibleDepartures,
  workerLoads,
} from './cluster.ts';

function worker(workerId: string, extra: Partial<WorkerView> = {}): WorkerView {
  return {
    workerId,
    address: '10.0.0.3:9095',
    status: 'ALIVE',
    assignedBodies: 80,
    lastComputeMs: 5,
    artificialDelayMs: 0,
    colorIndex: 0,
    ...extra,
  };
}

function view(...workers: WorkerView[]): ClusterView {
  return { workers, ring: workers.map((w, i) => ({ workerId: w.workerId, angle: i / 10 })), virtualNodesPerWorker: 128 };
}

describe('painel do cluster', () => {
  it('deve mostrar quem saiu por 3 s com o motivo, mesmo se a visão sem ele chegou antes do evento', () => {
    let estado = applyView(emptyCluster(), view(worker('w1'), worker('w2', { colorIndex: 1 })), 0);
    estado = applyView(estado, view(worker('w1')), 100);

    estado = recordDeparture(estado, 'w2', 'falha em ComputeForces: DEADLINE_EXCEEDED', 200);

    expect(estado.workers.map((w) => w.workerId)).toEqual(['w1']);
    expect(visibleDepartures(estado, 200)).toEqual([
      { worker: worker('w2', { colorIndex: 1, status: 'DEAD' }), reason: 'prazo de cálculo estourado', at: 200 },
    ]);
    expect(visibleDepartures(estado, 200 + DEPARTED_VISIBLE_MS)).toEqual([]);
  });

  it('deve tirar a saída quando o worker volta ao anel e descartar as que já expiraram', () => {
    let estado = recordDeparture(emptyCluster(), 'w9', 'heartbeat expirado', 0);
    estado = recordDeparture(estado, 'w8', 'desligamento', 2000);

    estado = applyView(estado, view(worker('w8')), 3500);

    expect(estado.departures).toEqual([]);
    expect(estado.lastSeen.w8).toEqual(worker('w8'));
  });

  it('deve montar um cartão mínimo quando o worker que saiu nunca foi visto', () => {
    const estado = recordDeparture(emptyCluster(), 'w7', 'desligamento', 0);

    expect(estado.departures[0].worker).toMatchObject({ workerId: 'w7', status: 'DEAD', colorIndex: -1 });
  });

  it('deve traduzir os códigos gRPC e manter os motivos já em português', () => {
    expect(departureReason('falha em ComputeForces: UNAVAILABLE')).toBe('sem conexão');
    expect(departureReason('heartbeat expirado')).toBe('heartbeat expirado');
  });

  it('deve encurtar o id tirando o prefixo', () => {
    expect(shortWorkerId('worker-3f2a9c1b7d0e')).toBe('3f2a9c1b');
    expect(shortWorkerId('w1')).toBe('w1');
  });
});

describe('barras de tempo', () => {
  it('deve somar o atraso ao cálculo e pintar de vermelho só o mais lento', () => {
    const cargas = workerLoads([worker('w1', { artificialDelayMs: 800 }), worker('w2')], { w1: 4, w2: 6 });

    expect(cargas).toEqual([
      { computeMs: 4, delayMs: 800, totalMs: 804, fraction: 1, slowest: true },
      { computeMs: 6, delayMs: 0, totalMs: 6, fraction: 6 / 804, slowest: false },
    ]);
  });

  it('deve usar o último tick sem métricas e não pintar nada com um worker só ou sem tempo', () => {
    expect(workerLoads([worker('w1', { lastComputeMs: 3 })])).toEqual([
      { computeMs: 3, delayMs: 0, totalMs: 3, fraction: 1, slowest: false },
    ]);
    expect(workerLoads([worker('w1', { lastComputeMs: 0 }), worker('w2', { lastComputeMs: 0 })]).map((l) => l.fraction)).toEqual([0, 0]);
  });
});
