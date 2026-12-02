import { create } from 'zustand';
import { createJSONStorage, persist } from 'zustand/middleware';
import type { ClusterView, EventMessage, MetricsMessage, RunState } from '../contract/messages.ts';
import type { BodyDescription } from '../lib/body-info.ts';
import { type ClusterState, applyView, emptyCluster, recordDeparture } from '../lib/cluster.ts';
import { type MarkKind, type MetricsSeries, addMark, addSample, emptySeries } from '../lib/metrics.ts';
import type { EventFilter, EventLine } from '../lib/events.ts';
import { addToFeed, type FeedItem } from '../lib/feed.ts';
import type { ToolId } from '../lib/slingshot.ts';

/** Máximo de itens no feed de eventos. */
const MAX_EVENTS = 50;

/** Situação da conexão com o gateway. */
export type ConnectionStatus = 'conectando' | 'aberta' | 'reconectando';

/**
 * Resumo do quadro atual para a barra superior.
 *
 * @property runState `null` quando não chegam quadros há mais de 3 s.
 * @property rate tempo simulado por segundo de relógio; `null` enquanto não há amostras suficientes.
 */
export interface FrameSummary {
  tick: number;
  simTime: number;
  bodyCount: number;
  runState: RunState | null;
  rate: number | null;
}

/** Seções recolhíveis do painel direito. */
export type AsideSection = 'cluster' | 'metrics';

/**
 * Estado da interface que os componentes React exibem.
 *
 * @property slider posição do slider de massa, de 0 a 1.
 * @property followId corpo que a câmera acompanha; só o selecionado pode ser seguido.
 * @property card conteúdo do cartão do corpo selecionado, recalculado algumas vezes por segundo.
 * @property metrics métricas do último segundo, ou `null` antes da primeira.
 * @property series ticks por segundo e eventos de cluster dos últimos 60 s, para o gráfico.
 * @property lastRebalance texto do último rebalanceamento e o instante em que chegou.
 * @property sections seções abertas do painel direito.
 * @property coordinatorAvailable `false` enquanto o gateway avisa que o coordenador parou de publicar.
 * @property lastCheckpointTick tick do último checkpoint gravado (ou restaurado) visto nesta sessão.
 */
export interface UiState {
  connection: ConnectionStatus;
  gatewayId: string | null;
  nickname: string;
  toolId: ToolId;
  slider: number;
  trailsEnabled: boolean;
  colorByWorker: boolean;
  gridEnabled: boolean;
  selectedId: string | null;
  followId: string | null;
  scenarioId: string | null;
  summary: FrameSummary | null;
  card: BodyDescription | null;
  events: FeedItem[];
  helpOpen: boolean;
  navbarOpen: boolean;
  asideOpen: boolean;
  feedFilter: EventFilter;
  mineOnly: boolean;
  cluster: ClusterState;
  metrics: MetricsMessage | null;
  series: MetricsSeries;
  lastRebalance: { text: string; at: number } | null;
  sections: Record<AsideSection, boolean>;
  coordinatorAvailable: boolean;
  lastCheckpointTick: number | null;
  setConnection: (connection: ConnectionStatus, gatewayId?: string) => void;
  setNickname: (nickname: string) => void;
  setTool: (toolId: ToolId) => void;
  setSlider: (slider: number) => void;
  setTrailsEnabled: (enabled: boolean) => void;
  setColorByWorker: (enabled: boolean) => void;
  setGridEnabled: (enabled: boolean) => void;
  select: (bodyId: string | null) => void;
  setFollow: (bodyId: string | null) => void;
  setScenario: (scenarioId: string) => void;
  setSummary: (summary: FrameSummary | null, card: BodyDescription | null) => void;
  addEvent: (event: EventMessage, line: EventLine) => void;
  setHelpOpen: (open: boolean) => void;
  toggleNavbar: () => void;
  toggleAside: () => void;
  setFeedFilter: (filter: EventFilter, mineOnly: boolean) => void;
  setClusterView: (view: ClusterView, now: number) => void;
  recordDeparture: (workerId: string, reason: string, now: number) => void;
  setMetrics: (metrics: MetricsMessage, now: number) => void;
  markClusterEvent: (kind: MarkKind, now: number) => void;
  setRebalance: (text: string, now: number) => void;
  toggleSection: (section: AsideSection) => void;
  setCoordinatorAvailable: (available: boolean) => void;
  setLastCheckpoint: (tick: number) => void;
}

let nextEventId = 1;

/** Campos guardados no navegador entre visitas. */
const PERSISTED = [
  'nickname',
  'toolId',
  'slider',
  'trailsEnabled',
  'colorByWorker',
  'gridEnabled',
  'navbarOpen',
  'asideOpen',
  'feedFilter',
  'mineOnly',
  'sections',
] as const;

/** Store da interface (Zustand); as preferências ficam no `localStorage` (chave `orbithash.ui`). */
export const useUi = create<UiState>()(persist((set) => ({
  connection: 'conectando',
  gatewayId: null,
  nickname: `Visitante ${Math.floor(100 + Math.random() * 900)}`,
  toolId: 'SELECT',
  slider: 0.5,
  trailsEnabled: true,
  colorByWorker: true,
  gridEnabled: false,
  selectedId: null,
  followId: null,
  scenarioId: null,
  summary: null,
  card: null,
  events: [],
  helpOpen: false,
  navbarOpen: true,
  asideOpen: true,
  feedFilter: 'all',
  mineOnly: false,
  cluster: emptyCluster(),
  metrics: null,
  series: emptySeries(),
  lastRebalance: null,
  sections: { cluster: true, metrics: true },
  coordinatorAvailable: true,
  lastCheckpointTick: null,
  setConnection: (connection, gatewayId) => set((state) => ({ connection, gatewayId: gatewayId ?? state.gatewayId })),
  setNickname: (nickname) => set({ nickname }),
  setTool: (toolId) => set({ toolId }),
  setSlider: (slider) => set({ slider }),
  setTrailsEnabled: (trailsEnabled) => set({ trailsEnabled }),
  setColorByWorker: (colorByWorker) => set({ colorByWorker }),
  setGridEnabled: (gridEnabled) => set({ gridEnabled }),
  select: (selectedId) =>
    set((state) => ({
      selectedId,
      card: selectedId === null ? null : state.card,
      followId: state.followId === selectedId ? state.followId : null,
    })),
  setFollow: (followId) => set({ followId }),
  setScenario: (scenarioId) => set({ scenarioId }),
  setSummary: (summary, card) => set({ summary, card }),
  addEvent: (event, line) => set((state) => ({ events: addToFeed(state.events, event, line, new Date(), nextEventId++, MAX_EVENTS) })),
  setHelpOpen: (helpOpen) => set({ helpOpen }),
  toggleNavbar: () => set((state) => ({ navbarOpen: !state.navbarOpen })),
  toggleAside: () => set((state) => ({ asideOpen: !state.asideOpen })),
  setFeedFilter: (feedFilter, mineOnly) => set({ feedFilter, mineOnly }),
  setClusterView: (view, now) => set((state) => ({ cluster: applyView(state.cluster, view, now) })),
  recordDeparture: (workerId, reason, now) =>
    set((state) => ({ cluster: recordDeparture(state.cluster, workerId, reason, now) })),
  setMetrics: (metrics, now) => set((state) => ({ metrics, series: addSample(state.series, now, metrics.ticksPerSecond) })),
  markClusterEvent: (kind, now) => set((state) => ({ series: addMark(state.series, now, kind) })),
  setRebalance: (text, now) => set({ lastRebalance: { text, at: now } }),
  toggleSection: (section) => set((state) => ({ sections: { ...state.sections, [section]: !state.sections[section] } })),
  setCoordinatorAvailable: (coordinatorAvailable) => set({ coordinatorAvailable }),
  setLastCheckpoint: (lastCheckpointTick) => set({ lastCheckpointTick }),
}), {
  name: 'orbithash.ui',
  storage: createJSONStorage(() => localStorage),
  partialize: (state) => Object.fromEntries(PERSISTED.map((key) => [key, state[key]])) as Partial<UiState>,
}));
