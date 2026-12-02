import { describe, expect, it } from 'vitest';
import { parseServerMessage } from './messages.ts';

describe('parseServerMessage', () => {
  it('deve aceitar os tipos tratados e marcar os demais como desconhecidos', () => {
    expect(parseServerMessage('{"type":"error","message":"devagar"}')).toEqual({ type: 'error', message: 'devagar' });
    expect(parseServerMessage('{"type":"metrics","ticksPerSecond":30}')).toEqual({ type: 'metrics', ticksPerSecond: 30 });
    expect(parseServerMessage('{"type":"coordinator","available":false}')).toEqual({ type: 'coordinator', available: false });
    expect(parseServerMessage('{"type":"teleporte"}')).toEqual({ type: 'unknown' });
  });

  it('deve recusar texto que não é um objeto JSON com type', () => {
    expect(parseServerMessage('não é json')).toBeNull();
    expect(parseServerMessage('[1,2]')).toBeNull();
    expect(parseServerMessage('null')).toBeNull();
  });
});
