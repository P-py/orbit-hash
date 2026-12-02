import type { StateFrame } from '../contract/messages.ts';

/** Quadro guardado com o instante de chegada e o índice de cada corpo pelo id. */
export interface FrameSnapshot {
  frame: StateFrame;
  receivedAt: number;
  indexById: Map<string, number>;
}

/** Os dois últimos quadros, para interpolar as posições entre eles. */
export interface FrameBuffer {
  previous: FrameSnapshot | null;
  current: FrameSnapshot | null;
}

/** Buffer vazio. */
export function createFrameBuffer(): FrameBuffer {
  return { previous: null, current: null };
}

/**
 * Guarda um quadro novo e mantém o anterior para a interpolação.
 *
 * O tick só volta quando o universo foi trocado (cenário carregado ou reiniciado). Nesse caso o quadro
 * anterior é de outro universo e é descartado, para não interpolar entre os dois.
 *
 * @param receivedAt instante de chegada (`performance.now()`).
 * @returns `true` quando o quadro é de um universo novo.
 */
export function acceptFrame(buffer: FrameBuffer, frame: StateFrame, receivedAt: number): boolean {
  const replaced = buffer.current !== null && frame.tick < buffer.current.frame.tick;
  const indexById = new Map(frame.ids.map((id, i) => [id, i]));
  buffer.previous = replaced ? null : buffer.current;
  buffer.current = { frame, receivedAt, indexById };
  return replaced;
}

/**
 * Posição de um corpo interpolada entre o quadro anterior e o atual.
 *
 * Mostra o movimento com um quadro de atraso: no instante em que o quadro chega, o corpo está na
 * posição anterior, e vai até a atual ao longo do intervalo entre quadros. Isso suaviza a animação
 * quando os quadros chegam a ~15–20 Hz e a tela roda a 60 Hz.
 *
 * @param i índice do corpo no quadro atual, que precisa existir.
 * @param now instante do desenho (`performance.now()`).
 */
export function interpolatedPosition(buffer: FrameBuffer, i: number, now: number): [number, number] {
  const { frame, receivedAt } = buffer.current!;
  const x = frame.x[i];
  const y = frame.y[i];
  const previous = buffer.previous;
  if (!previous) return [x, y];
  const j = previous.indexById.get(frame.ids[i]);
  if (j === undefined) return [x, y];
  const interval = receivedAt - previous.receivedAt;
  if (interval <= 0) return [x, y];
  const alpha = Math.min(1, Math.max(0, (now - receivedAt) / interval));
  return [
    previous.frame.x[j] + (x - previous.frame.x[j]) * alpha,
    previous.frame.y[j] + (y - previous.frame.y[j]) * alpha,
  ];
}
