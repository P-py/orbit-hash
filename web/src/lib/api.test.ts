import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, getJson, postJson } from './api.ts';

function respond(status: number, body: unknown) {
  const fetch = vi.fn(async () => ({
    ok: status >= 200 && status < 300,
    status,
    json: async () => {
      if (body === undefined) throw new SyntaxError('sem JSON');
      return body;
    },
  }));
  vi.stubGlobal('fetch', fetch);
  return fetch;
}

describe('api', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('deve mandar JSON no POST com corpo e nada sem corpo', async () => {
    const fetch = respond(200, { state: 'PAUSED' });

    await postJson('/api/universe/scenario', { scenarioId: 'vazio' });
    const pausado = await postJson<{ state: string }>('/api/universe/pause');

    expect(fetch.mock.calls[0]).toEqual([
      '/api/universe/scenario',
      { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{"scenarioId":"vazio"}' },
    ]);
    expect(fetch.mock.calls[1]).toEqual(['/api/universe/pause', { method: 'POST', headers: {}, body: undefined }]);
    expect(pausado.state).toBe('PAUSED');
  });

  it('deve lançar a mensagem do gateway quando o status é de erro', async () => {
    respond(404, { error: 'nao-encontrado', message: 'Cenário inexistente: x' });

    await expect(getJson('/api/x')).rejects.toEqual(new ApiError('Cenário inexistente: x'));
  });

  it('deve lançar o status quando a resposta de erro não é JSON', async () => {
    respond(502, undefined);

    await expect(getJson('/api/x')).rejects.toThrow('O gateway respondeu 502');
  });
});
