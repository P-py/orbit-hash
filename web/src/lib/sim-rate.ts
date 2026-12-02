/** Janela usada para medir o ritmo da simulação. */
const WINDOW_MS = 5000;
/** Intervalo mínimo de amostras para dar um número estável. */
const MIN_SPAN_MS = 1000;

/**
 * Medidor do ritmo da simulação: quanto tempo simulado passa por segundo de relógio.
 *
 * @property samples pares `[instante em ms, tempo simulado]`, do mais antigo ao mais recente.
 */
export interface RateMeter {
  samples: [number, number][];
}

/** Medidor vazio. */
export function createRateMeter(): RateMeter {
  return { samples: [] };
}

/**
 * Registra o tempo simulado de um quadro e devolve o ritmo nos últimos 5 s.
 *
 * Tempo simulado que volta (universo trocado) zera as amostras.
 *
 * @param now instante de chegada do quadro (`performance.now()`).
 * @returns unidades de tempo simulado por segundo, ou `null` com menos de 1 s de amostras.
 */
export function sampleRate(meter: RateMeter, simTime: number, now: number): number | null {
  const last = meter.samples.at(-1);
  if (last && simTime < last[1]) meter.samples.length = 0;
  meter.samples.push([now, simTime]);
  while (meter.samples.length > 2 && now - meter.samples[0][0] > WINDOW_MS) meter.samples.shift();
  const [firstAt, firstSim] = meter.samples[0];
  const span = now - firstAt;
  return span < MIN_SPAN_MS ? null : ((simTime - firstSim) * 1000) / span;
}
