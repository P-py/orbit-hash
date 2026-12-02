/**
 * Estado da interface: os dois últimos quadros (para interpolar) e a situação da conexão.
 *
 * @returns {object} estado inicial.
 */
export function createStore() {
  return {
    gatewayId: null,
    connection: 'conectando',
    previous: null,
    current: null,
  };
}

/**
 * Guarda um quadro novo e mantém o anterior para a interpolação.
 *
 * @param {object} store estado da interface.
 * @param {object} frame mensagem `{"type":"state"}`.
 * @param {number} receivedAt instante de chegada (`performance.now()`).
 */
export function acceptFrame(store, frame, receivedAt) {
  const indexById = new Map(frame.ids.map((id, i) => [id, i]));
  store.previous = store.current;
  store.current = { frame, receivedAt, indexById };
}

/**
 * Posição de um corpo interpolada entre o quadro anterior e o atual.
 *
 * Mostra o movimento com um quadro de atraso: no instante em que o quadro chega, o corpo está na
 * posição anterior, e vai até a atual ao longo do intervalo entre quadros. Isso suaviza a animação
 * quando os quadros chegam a ~15–20 Hz e a tela roda a 60 Hz.
 *
 * @param {object} store estado da interface.
 * @param {number} i índice do corpo no quadro atual.
 * @param {number} now instante do desenho (`performance.now()`).
 * @returns {[number, number]} posição no mundo.
 */
export function interpolatedPosition(store, i, now) {
  const { frame, receivedAt } = store.current;
  const x = frame.x[i];
  const y = frame.y[i];
  const previous = store.previous;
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
