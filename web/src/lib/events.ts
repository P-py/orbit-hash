import type { EventMessage } from '../contract/messages.ts';
import { departureReason } from './cluster.ts';
import { rebalanceText } from './ring.ts';


/** Linha do feed de eventos. */
export interface EventLine {
  icon: string;
  text: string;
  muted: boolean;
}


/** Ícone e texto curto, em português, de um evento recebido do gateway. */
export function describeEvent(event: EventMessage): EventLine {
  const data = event.data ?? {};
  const s = (key: string) => String(data[key] ?? '');
  switch (event.key) {
    case 'universe.command-applied':
      return { icon: '✋', text: `#${s('seq')} ${s('summary')}`, muted: data.accepted !== true };
    case 'cluster.worker-joined':
      return { icon: '➕', text: `${s('workerId')} entrou no anel`, muted: false };
    case 'cluster.worker-left':
      return { icon: '➖', text: `${s('workerId')} saiu (${departureReason(s('reason'))})`, muted: false };
    case 'cluster.rebalanced':
      return { icon: '⚖️', text: `${rebalanceText(data.moved, data.total, data.movedIfModulo)}; ${s('cause')}`, muted: false };
    case 'universe.scenario-loaded':
      return { icon: '🌌', text: `cenário ${s('scenarioId')} carregado (${s('bodyCount')} corpos)`, muted: false };
    case 'universe.restored':
      return { icon: '♻️', text: `restaurado do tick ${s('restoredTick')}`, muted: false };
    case 'universe.collision':
      return { icon: '💥', text: `colisão: ${s('bodyA')} e ${s('bodyB')}`, muted: false };
    case 'universe.escape':
      return { icon: '🚀', text: `${s('bodyId')} escapou do sistema`, muted: false };
    case 'universe.orbit':
      return { icon: '🔁', text: `${s('bodyId')} completou a órbita ${s('orbitNumber')}`, muted: true };
    default:
      return { icon: '•', text: event.key, muted: true };
  }
}

/** Diz se o evento entra no feed: os checkpoints saem a cada ~3 s e aparecem só na barra superior. */
export function showsInFeed(key: string): boolean {
  return key !== 'universe.checkpoint-saved';
}

/** Filtro do feed por categoria de evento. */
export type EventFilter = 'all' | 'commands' | 'cluster' | 'universe';

/** Categoria do evento: comandos dos usuários, mudanças do cluster ou o restante do universo. */
export function eventCategory(key: string): Exclude<EventFilter, 'all'> {
  if (key === 'universe.command-applied') return 'commands';
  if (key.startsWith('cluster.')) return 'cluster';
  return 'universe';
}

/**
 * Diz se o evento aparece no feed com o filtro escolhido.
 *
 * @param mineOnly mostra só os comandos enviados com o apelido `nickname`.
 */
export function matchesFilter(event: EventMessage, filter: EventFilter, mineOnly: boolean, nickname: string): boolean {
  if (filter !== 'all' && eventCategory(event.key) !== filter) return false;
  return !mineOnly || (event.key === 'universe.command-applied' && event.data.issuedBy === nickname);
}
