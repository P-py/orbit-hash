const MAX_ITEMS = 50;
const percent = new Intl.NumberFormat('pt-BR', { style: 'percent', maximumFractionDigits: 0 });
const clock = new Intl.DateTimeFormat('pt-BR', { hour: '2-digit', minute: '2-digit', second: '2-digit' });

function share(part, total) {
  return total > 0 ? percent.format(part / total) : '0%';
}

/**
 * Ícone e texto curto, em português, de um evento recebido do gateway.
 *
 * @param {object} event mensagem `{"type":"event","key":…,"tick":…,"data":{…}}`.
 * @returns {{ icon: string, text: string, muted: boolean }} linha do feed.
 */
export function describeEvent(event) {
  const data = event.data ?? {};
  switch (event.key) {
    case 'universe.command-applied':
      return { icon: '✋', text: `#${data.seq} ${data.summary}`, muted: !data.accepted };
    case 'cluster.worker-joined':
      return { icon: '➕', text: `${data.workerId} entrou no anel`, muted: false };
    case 'cluster.worker-left':
      return { icon: '➖', text: `${data.workerId} saiu (${data.reason})`, muted: false };
    case 'cluster.rebalanced':
      return {
        icon: '⚖️',
        text: `rebalanceado: ${share(data.moved, data.total)} dos corpos mudaram de dono ` +
          `(com módulo seriam ${share(data.movedIfModulo, data.total)})`,
        muted: false,
      };
    case 'universe.scenario-loaded':
      return { icon: '🌌', text: `cenário ${data.scenarioId} carregado (${data.bodyCount} corpos)`, muted: false };
    case 'universe.restored':
      return { icon: '♻️', text: `restaurado do tick ${data.restoredTick} (${data.lostTicks} ticks perdidos)`, muted: false };
    case 'universe.checkpoint-saved':
      return { icon: '💾', text: `checkpoint ${data.checkpointId} salvo`, muted: true };
    case 'universe.collision':
      return { icon: '💥', text: `colisão: ${data.bodyA} e ${data.bodyB}`, muted: false };
    case 'universe.escape':
      return { icon: '🚀', text: `${data.bodyId} escapou do sistema`, muted: false };
    case 'universe.orbit':
      return { icon: '🔁', text: `${data.bodyId} completou a órbita ${data.orbitNumber}`, muted: true };
    default:
      return { icon: '•', text: event.key, muted: true };
  }
}

/**
 * Lista de eventos com no máximo 50 itens, o mais recente no topo.
 *
 * @param {HTMLOListElement} list elemento que recebe os itens.
 * @returns {{ add: (event: object) => void }} inclusão de um evento.
 */
export function createEventsFeed(list) {
  return {
    add(event) {
      const { icon, text, muted } = describeEvent(event);
      const item = document.createElement('li');
      if (muted) item.className = 'muted';
      const time = document.createElement('time');
      time.textContent = clock.format(new Date());
      const label = document.createElement('span');
      label.textContent = `${icon} ${text}`;
      item.append(time, label);
      list.prepend(item);
      while (list.children.length > MAX_ITEMS) list.lastElementChild.remove();
    },
  };
}
