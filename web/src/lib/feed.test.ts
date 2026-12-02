import { describe, expect, it } from 'vitest';
import type { EventMessage } from '../contract/messages.ts';
import { describeEvent } from './events.ts';
import { addToFeed, type FeedItem } from './feed.ts';

const event = (key: string, data: Record<string, unknown> = {}): EventMessage => ({ type: 'event', key, tick: 1, data });
const at = (ms: number) => new Date(ms);

function add(items: FeedItem[], e: EventMessage, ms: number, id: number, max = 50) {
  return addToFeed(items, e, describeEvent(e), at(ms), id, max);
}

describe('addToFeed', () => {
  it('deve agrupar as órbitas do mesmo segundo numa linha só, no topo', () => {
    let items: FeedItem[] = [];
    items = add(items, event('universe.orbit', { bodyId: 'mercury', orbitNumber: 1 }), 10_100, 1);
    items = add(items, event('universe.collision', { bodyA: 'a', bodyB: 'b' }), 10_200, 2);
    items = add(items, event('universe.orbit', { bodyId: 'venus', orbitNumber: 1 }), 10_300, 3);
    items = add(items, event('universe.orbit', { bodyId: 'earth', orbitNumber: 1 }), 10_900, 4);

    expect(items.map((item) => [item.id, item.count, item.line.text])).toEqual([
      [1, 3, '3 órbitas completadas'],
      [2, 1, 'colisão: a e b'],
    ]);
    expect(items[0].line).toEqual({ icon: '🔁', text: '3 órbitas completadas', muted: true });
  });

  it('deve abrir uma linha nova no segundo seguinte e agrupar colisões', () => {
    let items: FeedItem[] = [];
    items = add(items, event('universe.collision', { bodyA: 'a', bodyB: 'b' }), 10_900, 1);
    items = add(items, event('universe.collision', { bodyA: 'c', bodyB: 'd' }), 11_000, 2);
    items = add(items, event('universe.collision', { bodyA: 'e', bodyB: 'f' }), 11_500, 3);

    expect(items.map((item) => [item.id, item.line.text])).toEqual([
      [2, '2 colisões'],
      [1, 'colisão: a e b'],
    ]);
  });

  it('não deve agrupar os demais eventos e deve respeitar o máximo de itens', () => {
    let items: FeedItem[] = [];
    for (let i = 1; i <= 4; i += 1) items = add(items, event('universe.escape', { bodyId: `c${i}` }), 10_000, i, 3);

    expect(items.map((item) => item.id)).toEqual([4, 3, 2]);
    expect(items.every((item) => item.count === 1)).toBe(true);
  });
});
