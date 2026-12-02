import type { FaultResult } from '../contract/messages.ts';
import { postJson } from '../lib/api.ts';
import { notify } from './session.ts';

async function inject(url: string, body?: unknown): Promise<void> {
  try {
    const result = await postJson<FaultResult>(url, body);
    notify(result.message, result.applied ? 'teal' : 'orange');
  } catch (error) {
    notify((error as Error).message, 'red');
  }
}

/** Deixa um worker lento: atraso de 0 a 3000 ms antes de cada cálculo. */
export function setWorkerDelay(workerId: string, delayMs: number): Promise<void> {
  return inject(`/api/chaos/workers/${encodeURIComponent(workerId)}/delay`, { delayMs });
}

/** Derruba um worker; os corpos dele passam para os demais. */
export function crashWorker(workerId: string): Promise<void> {
  return inject(`/api/chaos/workers/${encodeURIComponent(workerId)}/crash`);
}
