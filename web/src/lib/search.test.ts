import { describe, expect, it } from 'vitest';
import { frameOf } from '../test/frames.ts';
import { searchBodies } from './search.ts';

const frame = frameOf(['ast-0001', 'earth', 'u-12', 'mars', 'u-1', 'ast-0012'].map((id) => ({ id, kind: 2, x: 0, y: 0, m: 1 })));

describe('busca de corpos', () => {
  it('deve pôr o id exato primeiro, depois o prefixo e depois o que contém o texto', () => {
    expect(searchBodies(frame, 'U-1', 10)).toEqual([4, 2]);
    expect(searchBodies(frame, '12', 10)).toEqual([2, 5]);
  });

  it('deve limitar a quantidade e devolver os primeiros corpos quando a busca é vazia', () => {
    expect(searchBodies(frame, 'a', 2)).toEqual([0, 5]);
    expect(searchBodies(frame, '  ', 3)).toEqual([0, 1, 2]);
    expect(searchBodies(frame, 'plutão', 5)).toEqual([]);
  });
});
