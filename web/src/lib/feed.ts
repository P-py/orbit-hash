import type { EventMessage } from '../contract/messages.ts';
import type { EventLine } from './events.ts';

/**
 * Item do feed: o primeiro evento, a linha exibida, a hora local de chegada e quantos eventos ele
 * agrupa.
 */
export interface FeedItem {
  id: number;
  receivedAt: Date;
  event: EventMessage;
  line: EventLine;
  count: number;
}

/** Eventos que podem chegar às dezenas por segundo e viram uma linha só por segundo. */
const GROUPED_LINES: Record<string, (count: number) => EventLine> = {
  'universe.orbit': (count) => ({ icon: '🔁', text: `${count} órbitas completadas`, muted: true }),
  'universe.collision': (count) => ({ icon: '💥', text: `${count} colisões`, muted: false }),
};

function sameSecond(a: Date, b: Date): boolean {
  return Math.floor(a.getTime() / 1000) === Math.floor(b.getTime() / 1000);
}

/**
 * Acrescenta um evento no topo do feed (o mais recente primeiro), com no máximo `max` itens.
 *
 * Órbitas e colisões que chegam no mesmo segundo de relógio de um item do mesmo tipo entram nele: o
 * item passa a contar os eventos, mostra "N órbitas completadas" ou "N colisões" e volta ao topo.
 */
export function addToFeed(items: FeedItem[], event: EventMessage, line: EventLine, now: Date, id: number, max: number): FeedItem[] {
  const grouped = GROUPED_LINES[event.key];
  if (grouped) {
    for (let i = 0; i < items.length && sameSecond(items[i].receivedAt, now); i += 1) {
      if (items[i].event.key !== event.key) continue;
      const count = items[i].count + 1;
      return [{ ...items[i], count, line: grouped(count) }, ...items.slice(0, i), ...items.slice(i + 1)];
    }
  }
  return [{ id, receivedAt: now, event, line, count: 1 }, ...items].slice(0, max);
}
