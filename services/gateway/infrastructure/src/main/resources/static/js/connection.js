const INITIAL_DELAY_MS = 500;
const MAX_DELAY_MS = 5000;

/**
 * Abre o WebSocket do gateway e reconecta sozinho com espera crescente (0,5 s, 1 s, 2 s, até 5 s).
 *
 * @param {object} options
 * @param {string} options.url endereço `ws://…/ws`.
 * @param {(message: object) => void} options.onMessage chamado com cada mensagem JSON recebida.
 * @param {(status: 'aberta' | 'reconectando') => void} options.onStatus mudanças da conexão.
 * @returns {{ send: (message: object) => boolean }} envio de mensagens JSON (falso se desconectado).
 */
export function connect({ url, onMessage, onStatus }) {
  let socket = null;
  let delay = INITIAL_DELAY_MS;

  function open() {
    socket = new WebSocket(url);
    socket.addEventListener('open', () => {
      delay = INITIAL_DELAY_MS;
      onStatus('aberta');
    });
    socket.addEventListener('message', (event) => onMessage(JSON.parse(event.data)));
    socket.addEventListener('close', () => {
      onStatus('reconectando');
      setTimeout(open, delay);
      delay = Math.min(delay * 2, MAX_DELAY_MS);
    });
    socket.addEventListener('error', () => socket.close());
  }

  open();
  return {
    send(message) {
      if (socket?.readyState !== WebSocket.OPEN) return false;
      socket.send(JSON.stringify(message));
      return true;
    },
  };
}
