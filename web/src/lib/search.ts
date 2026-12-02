import type { StateFrame } from '../contract/messages.ts';

/**
 * Corpos cujo id contém o texto buscado, sem diferenciar maiúsculas: primeiro o id exato, depois os que
 * começam pelo texto, depois os demais; em cada grupo, na ordem do quadro.
 *
 * @returns índices no quadro, no máximo `limit`; com busca vazia, os primeiros corpos do quadro.
 */
export function searchBodies(frame: StateFrame, query: string, limit: number): number[] {
  const text = query.trim().toLowerCase();
  const exact: number[] = [];
  const prefix: number[] = [];
  const contains: number[] = [];
  for (let i = 0; i < frame.ids.length; i += 1) {
    const id = frame.ids[i].toLowerCase();
    if (id === text) exact.push(i);
    else if (id.startsWith(text)) prefix.push(i);
    else if (id.includes(text)) contains.push(i);
  }
  return [...exact, ...prefix, ...contains].slice(0, limit);
}
