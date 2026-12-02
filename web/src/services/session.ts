import { notifications } from '@mantine/notifications';
import type { ClientMessage, ClusterView, EventMessage, ServerMessage, StateFrame } from '../contract/messages.ts';
import { getJson } from '../lib/api.ts';
import { describeBody, unitsFor } from '../lib/body-info.ts';
import { describeEvent, showsInFeed } from '../lib/events.ts';
import { acceptFrame } from '../lib/frames.ts';
import { analyzeBody } from '../lib/orbit.ts';
import { rebalanceText } from '../lib/ring.ts';
import { sampleRate } from '../lib/sim-rate.ts';
import { clearTrails, recordFrame } from '../lib/trails.ts';
import { live, reframe } from '../state/live.ts';
import { useUi } from '../state/ui.ts';
import { type Connection, connect } from './connection.ts';

/** Sem quadros há mais que isso, a barra superior mostra "sem quadros recentes". */
const STALE_AFTER_MS = 3000;

let connection: Connection | null = null;

/** Mostra um aviso discreto. */
export function notify(message: string, color = 'gray'): void {
  notifications.show({ message, color, autoClose: 3000 });
}

/** Envia uma mensagem ao gateway, avisando quando não há conexão. */
export function send(message: ClientMessage): void {
  if (!connection?.send(message)) notify('Sem conexão com o gateway', 'red');
}

/** Envia o apelido atual ao gateway (necessário antes de qualquer comando). */
export function sendHello(): void {
  const nickname = useUi.getState().nickname.trim();
  if (nickname) send({ type: 'hello', nickname });
}

/** Pede a remoção do corpo selecionado. */
export function removeSelected(): void {
  const { selectedId } = useUi.getState();
  if (selectedId !== null) send({ type: 'remove', bodyId: selectedId });
}

/** Recalcula a órbita do corpo selecionado no quadro atual; desmarca se ele sumiu. */
export function refreshAnalysis(): void {
  const { selectedId, select } = useUi.getState();
  const index = selectedId === null ? undefined : live.buffer.current?.indexById.get(selectedId);
  if (index === undefined) {
    live.analysis = null;
    if (selectedId !== null) select(null);
    return;
  }
  live.analysis = analyzeBody(live.buffer.current!.frame, index);
}

function onFrame(frame: StateFrame) {
  if (acceptFrame(live.buffer, frame, performance.now())) {
    live.framed = false;
    clearTrails(live.trails);
  }
  recordFrame(live.trails, frame);
  live.rate = sampleRate(live.rateMeter, frame.simTime, performance.now());
  refreshAnalysis();
  if (!live.framed) reframe();
}

/** Busca a visão do cluster ao conectar, sem esperar a próxima difusão (até 5 s). */
function loadClusterView() {
  getJson<ClusterView>('/api/cluster')
    .then((view) => useUi.getState().setClusterView(view, performance.now()))
    .catch(() => notify('Não foi possível carregar a visão do cluster', 'orange'));
}

function onClusterEvent(event: EventMessage) {
  const ui = useUi.getState();
  const now = performance.now();
  const { data } = event;
  switch (event.key) {
    case 'cluster.worker-left':
      ui.recordDeparture(String(data.workerId), String(data.reason ?? ''), now);
      ui.markClusterEvent('left', now);
      break;
    case 'cluster.worker-joined':
      ui.markClusterEvent('joined', now);
      break;
    case 'cluster.rebalanced':
      ui.setRebalance(rebalanceText(data.moved, data.total, data.movedIfModulo), now);
      break;
  }
}

function onUniverseEvent(event: EventMessage) {
  const ui = useUi.getState();
  switch (event.key) {
    case 'universe.checkpoint-saved':
      ui.setLastCheckpoint(event.tick);
      break;
    case 'universe.restored':
      ui.setLastCheckpoint(Number(event.data.restoredTick));
      break;
    case 'universe.scenario-loaded':
      ui.select(null);
      ui.setScenario(String(event.data.scenarioId));
      break;
  }
}

function onMessage(message: ServerMessage) {
  const ui = useUi.getState();
  switch (message.type) {
    case 'welcome':
      ui.setConnection('aberta', message.gatewayId);
      ui.setCoordinatorAvailable(true);
      sendHello();
      loadClusterView();
      break;
    case 'cluster':
      ui.setClusterView(message, performance.now());
      break;
    case 'metrics':
      ui.setMetrics(message, performance.now());
      break;
    case 'coordinator':
      ui.setCoordinatorAvailable(message.available);
      break;
    case 'state':
      onFrame(message);
      break;
    case 'event':
      if (showsInFeed(message.key)) ui.addEvent(message, describeEvent(message));
      onClusterEvent(message);
      onUniverseEvent(message);
      break;
    case 'error':
      notify(message.message, 'orange');
      break;
    default:
      break;
  }
}

/**
 * Resume o quadro atual e o corpo selecionado para os componentes React; chamado algumas vezes por
 * segundo, e não a cada quadro.
 */
export function publishSummary(now: number): void {
  const current = live.buffer.current;
  const ui = useUi.getState();
  if (!current) return;
  const { frame } = current;
  const stale = now - current.receivedAt > STALE_AFTER_MS;
  const summary = {
    tick: frame.tick,
    simTime: frame.simTime,
    bodyCount: frame.ids.length,
    runState: stale ? null : frame.state,
    rate: stale ? null : live.rate,
  };
  const card = live.analysis ? describeBody(frame, live.analysis, unitsFor(ui.scenarioId)) : null;
  ui.setSummary(summary, card);
}

/**
 * Abre a sessão com o gateway que serviu a página.
 *
 * @returns função que fecha a sessão.
 */
export function startSession(): () => void {
  const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
  connection = connect(`${scheme}://${location.host}/ws`, onMessage, (status) => useUi.getState().setConnection(status));
  return () => {
    connection?.close();
    connection = null;
  };
}

/** Seleciona um corpo (ou nenhum) e atualiza na hora a órbita desenhada e o cartão. */
export function selectBody(bodyId: string | null): void {
  useUi.getState().select(bodyId);
  refreshAnalysis();
  publishSummary(performance.now());
}

/** Liga ou desliga a câmera seguindo o corpo selecionado. */
export function toggleFollow(): void {
  const { selectedId, followId, setFollow } = useUi.getState();
  if (selectedId === null) {
    notify('Selecione um corpo para seguir');
    return;
  }
  setFollow(followId === selectedId ? null : selectedId);
}

/** Seleciona um corpo e centraliza a câmera nele (busca). */
export function focusBody(bodyId: string): void {
  selectBody(bodyId);
  const current = live.buffer.current;
  const index = current?.indexById.get(bodyId);
  if (!current || index === undefined) return;
  live.camera.cx = current.frame.x[index];
  live.camera.cy = current.frame.y[index];
}
