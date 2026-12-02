import { screenToWorld, worldToScreen } from './camera.js';
import { referenceBody } from './orbit.js';
import { screenRadius } from './renderer.js';
import { interpolatedPosition } from './store.js';

/** Arraste, em pixels, que corresponde à velocidade de referência (circular no ponto). */
const REFERENCE_DRAG_PX = 100;
/** Arraste mínimo para contar como seta; abaixo disso, a velocidade é zero. */
const MIN_DRAG_PX = 4;
/** Distância máxima, em pixels, entre o clique e a borda de um corpo para selecioná-lo. */
const PICK_TOLERANCE_PX = 8;
/** Maior impulso aceito pelo domínio (`docs/03` §3). */
const MAX_IMPULSE = 50;
/**
 * Piso, em pixels de tela, da distância ao corpo de referência no cálculo da velocidade circular, para
 * que criar ou empurrar algo colado na estrela não gere velocidades absurdas.
 */
const MIN_DISTANCE_PX = 20;
const ARROW_COLOR = '#E6EDF3';

/**
 * Ferramentas da barra lateral. `massRange` é relativo à massa da estrela principal (`docs/05`); o
 * asteroide não tem faixa definida lá e usa 1e-10 a 1e-6 (decisão registrada em `docs/02`).
 */
export const TOOLS = {
  SELECT: { label: 'Selecionar', kind: null, massRange: null },
  PLANET: { label: 'Planeta', kind: 'PLANET', massRange: [1e-6, 1e-2] },
  STAR: { label: 'Estrela', kind: 'STAR', massRange: [0.1, 1] },
  ASTEROID: { label: 'Asteroide', kind: 'ASTEROID', massRange: [1e-10, 1e-6] },
  BLACK_HOLE: { label: 'Buraco negro', kind: 'BLACK_HOLE', massRange: [1, 10] },
  PUSH: { label: 'Empurrar', kind: null, massRange: null },
};

/**
 * Massa escolhida no slider, interpolada em escala logarítmica dentro da faixa da ferramenta.
 *
 * @param {number} slider posição do slider, de 0 a 1.
 * @param {number} referenceMass massa da estrela principal.
 * @returns {number} massa absoluta.
 */
export function massFor(tool, slider, referenceMass) {
  const [low, high] = tool.massRange;
  const exponent = Math.log10(low) + (Math.log10(high) - Math.log10(low)) * Math.min(1, Math.max(0, slider));
  return 10 ** exponent * referenceMass;
}

/**
 * Velocidade de referência num ponto: a velocidade circular √(G·M/r) em torno do corpo de referência.
 *
 * A distância tem um piso (`minDistance`) para não explodir perto do próprio corpo de referência.
 *
 * @returns {number} velocidade nas unidades do cenário.
 */
export function referenceSpeed(g, reference, x, y, minDistance) {
  const distance = Math.max(Math.hypot(x - reference.x, y - reference.y), minDistance, 1e-12);
  return Math.sqrt((g * reference.m) / distance);
}

/**
 * Converte um arraste na tela num vetor velocidade no mundo: a direção é a da seta e o módulo é
 * proporcional ao comprimento ([REFERENCE_DRAG_PX] pixels = `speed`).
 *
 * @param {[number, number]} start ponto inicial na tela.
 * @param {[number, number]} end ponto final na tela.
 * @param {number} speed velocidade de referência.
 * @returns {[number, number]} velocidade no mundo; zero para arrastes menores que [MIN_DRAG_PX].
 */
export function dragVelocity(start, end, speed) {
  const dx = end[0] - start[0];
  const dy = end[1] - start[1];
  const length = Math.hypot(dx, dy);
  if (length < MIN_DRAG_PX) return [0, 0];
  const magnitude = (speed * length) / REFERENCE_DRAG_PX;
  return [(dx / length) * magnitude, (-dy / length) * magnitude];
}

/**
 * Limita o módulo de um vetor.
 *
 * @returns {[number, number]} o vetor original ou reduzido até o módulo `max`.
 */
export function clampLength([x, y], max) {
  const length = Math.hypot(x, y);
  if (length <= max) return [x, y];
  return [(x / length) * max, (y / length) * max];
}

/**
 * Corpo sob o ponteiro: o mais próximo cuja borda na tela está a até [PICK_TOLERANCE_PX] pixels.
 *
 * @returns {number} índice no quadro atual, ou -1.
 */
export function bodyAt(store, camera, sx, sy, width, height, now) {
  if (!store.current) return -1;
  const { frame } = store.current;
  let best = -1;
  let bestGap = PICK_TOLERANCE_PX;
  for (let i = 0; i < frame.ids.length; i += 1) {
    const [x, y] = interpolatedPosition(store, i, now);
    const [bx, by] = worldToScreen(camera, x, y, width, height);
    const radius = screenRadius(frame, i, camera);
    const gap = Math.hypot(bx - sx, by - sy) - radius;
    if (gap <= bestGap) {
      best = i;
      bestGap = gap;
    }
  }
  return best;
}

/**
 * Controlador das ferramentas: transforma os gestos do botão esquerdo em seleção de corpo e em comandos
 * `spawn` e `impulse`, e desenha a seta do estilingue enquanto o usuário arrasta.
 *
 * @param {object} options
 * @param {object} options.store estado da interface.
 * @param {object} options.camera câmera atual.
 * @param {() => {width: number, height: number}} options.size tamanho do canvas em pixels CSS.
 * @param {(message: object) => void} options.send envio de uma mensagem ao gateway.
 * @param {(text: string) => void} options.notify aviso discreto ao usuário.
 * @param {(bodyId: string | null) => void} options.select chamado com o corpo clicado pela ferramenta
 *   Selecionar (`null` ao clicar no vazio).
 */
export function createToolController({ store, camera, size, send, notify, select }) {
  const state = { toolId: 'SELECT', slider: 0.5, drag: null };

  function minDistance() {
    return MIN_DISTANCE_PX / camera.scale;
  }

  // Sem corpo de referência (universo vazio) não há velocidade circular: a seta de referência passa a
  // valer percorrer o próprio comprimento na tela em 1 unidade de tempo.
  function screenSpeed() {
    return REFERENCE_DRAG_PX / camera.scale;
  }

  function spawn(drag, end) {
    const { frame } = store.current;
    const reference = referenceBody(frame);
    const { width, height } = size();
    const [x, y] = screenToWorld(camera, drag.start[0], drag.start[1], width, height);
    const speed = reference ? referenceSpeed(frame.g, reference, x, y, minDistance()) : screenSpeed();
    const [vx, vy] = dragVelocity(drag.start, end, speed);
    const tool = TOOLS[state.toolId];
    const mass = massFor(tool, state.slider, reference ? reference.m : 1);
    send({ type: 'spawn', kind: tool.kind, mass, x, y, vx, vy });
  }

  function push(drag, end) {
    const [dvx, dvy] = clampLength(dragVelocity(drag.start, end, drag.speed), MAX_IMPULSE);
    if (dvx === 0 && dvy === 0) return;
    send({ type: 'impulse', bodyId: drag.bodyId, dvx, dvy });
  }

  return {
    state,

    /** Massa atual do slider, relativa à estrela principal, ou `null` para Selecionar e Empurrar. */
    relativeMass() {
      const tool = TOOLS[state.toolId];
      return tool.massRange ? massFor(tool, state.slider, 1) : null;
    },

    /**
     * Começa um gesto com o botão esquerdo.
     *
     * @returns {boolean} verdadeiro se o gesto foi aceito.
     */
    pointerDown(sx, sy, now) {
      if (!store.current) return false;
      if (state.toolId === 'SELECT') {
        const { width, height } = size();
        const index = bodyAt(store, camera, sx, sy, width, height, now);
        select(index < 0 ? null : store.current.frame.ids[index]);
        return false;
      }
      if (state.toolId !== 'PUSH') {
        state.drag = { start: [sx, sy], end: [sx, sy] };
        return true;
      }
      const { width, height } = size();
      const index = bodyAt(store, camera, sx, sy, width, height, now);
      if (index < 0) {
        notify('Clique sobre um corpo para empurrá-lo');
        return false;
      }
      const { frame } = store.current;
      const reference = referenceBody(frame);
      const speed = reference
        ? referenceSpeed(frame.g, reference, frame.x[index], frame.y[index], minDistance())
        : screenSpeed();
      state.drag = { start: [sx, sy], end: [sx, sy], bodyId: frame.ids[index], speed };
      return true;
    },

    /** Atualiza a ponta da seta. */
    pointerMove(sx, sy) {
      if (state.drag) state.drag.end = [sx, sy];
    },

    /** Termina o gesto e envia o comando. */
    pointerUp(sx, sy) {
      const drag = state.drag;
      state.drag = null;
      if (!drag || !store.current) return;
      if (state.toolId === 'PUSH') push(drag, [sx, sy]);
      else spawn(drag, [sx, sy]);
    },

    /** Abandona o gesto em andamento. */
    cancel() {
      state.drag = null;
    },

    /** Desenha a seta do gesto em andamento por cima do universo. */
    draw(canvasContext, width, height, now) {
      const drag = state.drag;
      if (!drag) return;
      let [ax, ay] = drag.start;
      if (drag.bodyId && store.current) {
        const index = store.current.indexById.get(drag.bodyId);
        if (index !== undefined) {
          const [x, y] = interpolatedPosition(store, index, now);
          [ax, ay] = worldToScreen(camera, x, y, width, height);
          canvasContext.beginPath();
          canvasContext.arc(ax, ay, 10, 0, Math.PI * 2);
          canvasContext.strokeStyle = ARROW_COLOR;
          canvasContext.lineWidth = 1.5;
          canvasContext.stroke();
        }
      } else {
        canvasContext.beginPath();
        canvasContext.arc(ax, ay, 5, 0, Math.PI * 2);
        canvasContext.fillStyle = ARROW_COLOR;
        canvasContext.fill();
      }
      const dx = drag.end[0] - drag.start[0];
      const dy = drag.end[1] - drag.start[1];
      if (Math.hypot(dx, dy) < MIN_DRAG_PX) return;
      drawArrow(canvasContext, ax, ay, ax + dx, ay + dy);
    },
  };
}

function drawArrow(context, x0, y0, x1, y1) {
  const angle = Math.atan2(y1 - y0, x1 - x0);
  const head = 10;
  context.strokeStyle = ARROW_COLOR;
  context.fillStyle = ARROW_COLOR;
  context.lineWidth = 2;
  context.setLineDash([6, 4]);
  context.beginPath();
  context.moveTo(x0, y0);
  context.lineTo(x1, y1);
  context.stroke();
  context.setLineDash([]);
  context.beginPath();
  context.moveTo(x1, y1);
  context.lineTo(x1 - head * Math.cos(angle - 0.4), y1 - head * Math.sin(angle - 0.4));
  context.lineTo(x1 - head * Math.cos(angle + 0.4), y1 - head * Math.sin(angle + 0.4));
  context.closePath();
  context.fill();
}
