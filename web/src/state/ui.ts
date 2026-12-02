import { create } from 'zustand';
import type { EventMessage, RunState } from '../contract/messages.ts';
import type { BodyDescription } from '../lib/body-info.ts';
import type { EventLine } from '../lib/events.ts';
import type { ToolId } from '../lib/slingshot.ts';

/** Máximo de itens no feed de eventos. */
const MAX_EVENTS = 50;
const NICKNAME_KEY = 'orbithash.nickname';

/** Situação da conexão com o gateway. */
export type ConnectionStatus = 'conectando' | 'aberta' | 'reconectando';

/**
 * Resumo do quadro atual para a barra superior.
 *
 * @property runState `null` quando não chegam quadros há mais de 3 s.
 */
export interface FrameSummary {
  tick: number;
  simTime: number;
  bodyCount: number;
  runState: RunState | null;
}

/** Item do feed: o evento, a linha descrita e a hora local de chegada. */
export interface FeedItem {
  id: number;
  receivedAt: Date;
  event: EventMessage;
  line: EventLine;
}

/**
 * Estado da interface que os componentes React exibem.
 *
 * @property slider posição do slider de massa, de 0 a 1.
 * @property followId corpo que a câmera acompanha; só o selecionado pode ser seguido.
 * @property card conteúdo do cartão do corpo selecionado, recalculado algumas vezes por segundo.
 */
export interface UiState {
  connection: ConnectionStatus;
  gatewayId: string | null;
  nickname: string;
  toolId: ToolId;
  slider: number;
  trailsEnabled: boolean;
  selectedId: string | null;
  followId: string | null;
  scenarioId: string | null;
  summary: FrameSummary | null;
  card: BodyDescription | null;
  events: FeedItem[];
  helpOpen: boolean;
  setConnection: (connection: ConnectionStatus, gatewayId?: string) => void;
  setNickname: (nickname: string) => void;
  setTool: (toolId: ToolId) => void;
  setSlider: (slider: number) => void;
  setTrailsEnabled: (enabled: boolean) => void;
  select: (bodyId: string | null) => void;
  setFollow: (bodyId: string | null) => void;
  setScenario: (scenarioId: string) => void;
  setSummary: (summary: FrameSummary | null, card: BodyDescription | null) => void;
  addEvent: (event: EventMessage, line: EventLine) => void;
  setHelpOpen: (open: boolean) => void;
}

let nextEventId = 1;

function initialNickname(): string {
  return localStorage.getItem(NICKNAME_KEY) || `Visitante ${Math.floor(100 + Math.random() * 900)}`;
}

/** Store da interface (Zustand). */
export const useUi = create<UiState>()((set) => ({
  connection: 'conectando',
  gatewayId: null,
  nickname: initialNickname(),
  toolId: 'SELECT',
  slider: 0.5,
  trailsEnabled: true,
  selectedId: null,
  followId: null,
  scenarioId: null,
  summary: null,
  card: null,
  events: [],
  helpOpen: false,
  setConnection: (connection, gatewayId) => set((state) => ({ connection, gatewayId: gatewayId ?? state.gatewayId })),
  setNickname: (nickname) => {
    localStorage.setItem(NICKNAME_KEY, nickname);
    set({ nickname });
  },
  setTool: (toolId) => set({ toolId }),
  setSlider: (slider) => set({ slider }),
  setTrailsEnabled: (trailsEnabled) => set({ trailsEnabled }),
  select: (selectedId) =>
    set((state) => ({
      selectedId,
      card: selectedId === null ? null : state.card,
      followId: state.followId === selectedId ? state.followId : null,
    })),
  setFollow: (followId) => set({ followId }),
  setScenario: (scenarioId) => set({ scenarioId }),
  setSummary: (summary, card) => set({ summary, card }),
  addEvent: (event, line) =>
    set((state) => ({
      events: [{ id: nextEventId++, receivedAt: new Date(), event, line }, ...state.events].slice(0, MAX_EVENTS),
    })),
  setHelpOpen: (helpOpen) => set({ helpOpen }),
}));
