import { describe, expect, it } from 'vitest';
import { frameOf, SOLAR_G, SUN } from '../test/frames.ts';
import { describeBody, unitsFor } from './body-info.ts';
import { analyzeBody } from './orbit.ts';

describe('cartão do corpo', () => {
  const earth = { id: 'earth', kind: 2, x: 1, y: 0, vy: Math.sqrt(SOLAR_G), m: 3e-6, owner: 1 };

  it('deve mostrar órbita e unidades do Sistema Solar quando a Terra está presa ao Sol', () => {
    const frame = frameOf([SUN, earth]);

    const card = describeBody(frame, analyzeBody(frame, 1), unitsFor('sistema-solar'));

    expect(card.title).toBe('earth');
    expect(card.kind).toBe('Planeta');
    expect(card.rows).toContainEqual({ label: 'Período', text: '1 anos' });
    expect(card.rows).toContainEqual({ label: 'Em torno de', text: 'sun' });
    expect(card.rows.find((row) => row.label === 'Worker')?.color).toBe('#F28E2B');
    expect(card.rows[0].text).toContain('× estrela principal');
  });

  it('deve indicar trajetória de escape e unidades genéricas fora do Sistema Solar', () => {
    const frame = frameOf([SUN, { ...earth, vy: 20 }]);

    const card = describeBody(frame, analyzeBody(frame, 1), unitsFor('figura-oito'));

    expect(card.rows).toContainEqual({ label: 'Trajetória', text: 'de escape' });
    expect(card.notes).toContain('Valores nas unidades do cenário.');
  });

  it('deve explicar a ausência de órbita sem corpo dominante e em movimento radial', () => {
    const sozinho = frameOf([SUN]);
    const radial = frameOf([SUN, { ...earth, vy: 0, vx: 1 }]);

    const semDominante = describeBody(sozinho, analyzeBody(sozinho, 0), unitsFor(null));
    const semOrbita = describeBody(radial, analyzeBody(radial, 1), unitsFor('vazio'));

    expect(semDominante.notes[0]).toContain('Nenhum corpo mais massivo');
    expect(semDominante.rows).toContainEqual({ label: 'Worker', text: 'nenhum' });
    expect(semOrbita.notes[0]).toContain('radial');
  });
});
