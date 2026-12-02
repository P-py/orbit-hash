import type { EventMessage } from '../contract/messages.ts';
import { departureReason } from './cluster.ts';

const percent = new Intl.NumberFormat('pt-BR', { style: 'percent', maximumFractionDigits: 0 });

/** Linha do feed de eventos. */
export interface EventLine {
  icon: string;
  text: string;
  muted: boolean;
}

function share(part: unknown, total: unknown): string {
  return typeof part === 'number' && typeof total === 'number' && total > 0 ? percent.format(part / total) : '0%';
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
      return {
        icon: '⚖️',
        text:
          `rebalanceado: ${share(data.moved, data.total)} dos corpos mudaram de dono ` +
          `(com módulo seriam ${share(data.movedIfModulo, data.total)})`,
        muted: false,
      };
    case 'universe.scenario-loaded':
      return { icon: '🌌', text: `cenário ${s('scenarioId')} carregado (${s('bodyCount')} corpos)`, muted: false };
    case 'universe.restored':
      return { icon: '♻️', text: `restaurado do tick ${s('restoredTick')} (${s('lostTicks')} ticks perdidos)`, muted: false };
    case 'universe.checkpoint-saved':
      return { icon: '💾', text: `checkpoint ${s('checkpointId')} salvo`, muted: true };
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
