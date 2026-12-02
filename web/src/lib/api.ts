/** Erro de uma chamada à API, com a mensagem em português do gateway quando houver. */
export class ApiError extends Error {}

async function read<T>(response: Response): Promise<T> {
  const payload: unknown = await response.json().catch(() => null);
  if (!response.ok) {
    const message = (payload as { message?: unknown } | null)?.message;
    throw new ApiError(typeof message === 'string' ? message : `O gateway respondeu ${response.status}`);
  }
  return payload as T;
}

/**
 * Consulta a API do gateway.
 *
 * @throws ApiError quando o status não é 2xx.
 */
export async function getJson<T>(url: string): Promise<T> {
  return read<T>(await fetch(url));
}

/**
 * Envia um POST à API do gateway, com corpo JSON opcional.
 *
 * @throws ApiError com a mensagem do gateway (`{"error","message"}`) quando o status não é 2xx.
 */
export async function postJson<T>(url: string, body?: unknown): Promise<T> {
  const response = await fetch(url, {
    method: 'POST',
    headers: body === undefined ? {} : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  return read<T>(response);
}
