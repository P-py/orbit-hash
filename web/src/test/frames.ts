import type { StateFrame } from '../contract/messages.ts';

/**
 * Corpo de teste.
 *
 * @property kind número do tipo no contrato (1 = estrela, 2 = planeta…).
 */
export interface TestBody {
  id: string;
  kind: number;
  x: number;
  y: number;
  vx?: number;
  vy?: number;
  m: number;
  r?: number;
  owner?: number;
}

/** Constante gravitacional do Sistema Solar (UA, anos, M☉). */
export const SOLAR_G = 4 * Math.PI ** 2;

/** Monta um quadro de estado com os corpos dados. */
export function frameOf(bodies: TestBody[], options: { g?: number; tick?: number } = {}): StateFrame {
  return {
    type: 'state',
    tick: options.tick ?? 1,
    simTime: 0,
    state: 'RUNNING',
    g: options.g ?? SOLAR_G,
    ids: bodies.map((b) => b.id),
    kinds: bodies.map((b) => b.kind),
    x: bodies.map((b) => b.x),
    y: bodies.map((b) => b.y),
    vx: bodies.map((b) => b.vx ?? 0),
    vy: bodies.map((b) => b.vy ?? 0),
    r: bodies.map((b) => b.r ?? 0.01),
    m: bodies.map((b) => b.m),
    owner: bodies.map((b) => b.owner ?? -1),
  };
}

/** Sol parado na origem. */
export const SUN: TestBody = { id: 'sun', kind: 1, x: 0, y: 0, m: 1, r: 0.08 };
