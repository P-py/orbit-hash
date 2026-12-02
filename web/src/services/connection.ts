import { type ClientMessage, parseServerMessage, type ServerMessage } from '../contract/messages.ts';
import { INITIAL_DELAY_MS, nextDelay } from '../lib/reconnect.ts';

/** Conexão WebSocket aberta por [connect]. */
export interface Connection {
  /** Envia uma mensagem; falso se o WebSocket não está aberto. */
  send: (message: ClientMessage) => boolean;
  /** Fecha de vez, sem reconectar. */
  close: () => void;
}

/**
 * Abre o WebSocket do gateway e reconecta sozinho com espera crescente (0,5 s, 1 s, 2 s, até 5 s).
 *
 * @param onMessage chamado com cada mensagem reconhecida; textos inválidos são ignorados.
 */
export function connect(
  url: string,
  onMessage: (message: ServerMessage) => void,
  onStatus: (status: 'aberta' | 'reconectando') => void,
): Connection {
  let socket: WebSocket;
  let delay = INITIAL_DELAY_MS;
  let closed = false;
  let timer: ReturnType<typeof setTimeout> | undefined;

  function open() {
    socket = new WebSocket(url);
    socket.addEventListener('open', () => {
      delay = INITIAL_DELAY_MS;
      onStatus('aberta');
    });
    socket.addEventListener('message', (event: MessageEvent<string>) => {
      const message = parseServerMessage(event.data);
      if (message) onMessage(message);
    });
    socket.addEventListener('close', () => {
      if (closed) return;
      onStatus('reconectando');
      timer = setTimeout(open, delay);
      delay = nextDelay(delay);
    });
    socket.addEventListener('error', () => socket.close());
  }

  open();
  return {
    send(message) {
      if (socket.readyState !== WebSocket.OPEN) return false;
      socket.send(JSON.stringify(message));
      return true;
    },
    close() {
      closed = true;
      clearTimeout(timer);
      // Fechar durante o handshake gera aviso no navegador (acontece no StrictMode do React, que monta e
      // desmonta os efeitos duas vezes em desenvolvimento); espera abrir para fechar.
      if (socket.readyState === WebSocket.CONNECTING) socket.addEventListener('open', () => socket.close());
      else socket.close();
    },
  };
}
