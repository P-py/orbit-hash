import type { StateFrame } from '../contract/messages.ts';
import { formatNumber as n } from './format.ts';
import { type BodyAnalysis, type OrbitalElements, referenceBody } from './orbit.ts';
import { bodyColor, KIND_LABELS, kindName } from './palette.ts';

/**
 * Sufixos de unidade para exibição.
 *
 * @property generic `true` quando os valores vão sem unidade (unidades do próprio cenário).
 */
export interface Units {
  length: string;
  time: string;
  speed: string;
  mass: string;
  generic: boolean;
}

const SOLAR_UNITS: Units = { length: ' UA', time: ' anos', speed: ' UA/ano', mass: ' M☉', generic: false };
const SCENARIO_UNITS: Units = { length: '', time: '', speed: '', mass: '', generic: true };
const SOLAR_SCENARIOS = new Set(['sistema-solar', 'vazio']);

/** Unidades do cenário: UA, anos e massas solares no Sistema Solar e no Vazio; nos demais, sem unidade. */
export function unitsFor(scenarioId: string | null): Units {
  return scenarioId !== null && SOLAR_SCENARIOS.has(scenarioId) ? SOLAR_UNITS : SCENARIO_UNITS;
}

/** Linha do cartão; `color` mostra uma amostra de cor antes do texto. */
export interface InfoRow {
  label: string;
  text: string;
  color?: string;
}

/** Conteúdo do cartão de um corpo. */
export interface BodyDescription {
  title: string;
  kind: string;
  color: string;
  rows: InfoRow[];
  notes: string[];
}

/** Conteúdo do cartão do corpo analisado: tipo, massa, posição, velocidade, worker e órbita prevista. */
export function describeBody(frame: StateFrame, analysis: BodyAnalysis, units: Units): BodyDescription {
  const i = analysis.index;
  const reference = referenceBody(frame);
  const owner = frame.owner[i];
  const rows: InfoRow[] = [];
  const relative = reference >= 0 && reference !== i ? ` (${n(frame.m[i] / frame.m[reference])} × estrela principal)` : '';
  rows.push({ label: 'Massa', text: `${n(frame.m[i])}${units.mass}${relative}` });
  rows.push({ label: 'Raio', text: `${n(frame.r[i])}${units.length}` });
  rows.push({ label: 'Posição', text: `(${n(frame.x[i])}; ${n(frame.y[i])})${units.length}` });
  rows.push({ label: 'Velocidade', text: `${n(Math.hypot(frame.vx[i], frame.vy[i]))}${units.speed}` });
  rows.push(owner < 0 ? { label: 'Worker', text: 'nenhum' } : { label: 'Worker', text: `cor ${owner + 1}`, color: bodyColor(frame.kinds[i], owner) });
  const notes: string[] = [];
  const { primary, elements } = analysis;
  if (primary < 0) {
    notes.push('Nenhum corpo mais massivo por perto: a órbita de dois corpos não se aplica.');
  } else {
    rows.push({ label: 'Em torno de', text: frame.ids[primary] });
    if (!elements) {
      notes.push('Movimento radial: não há órbita definida.');
    } else {
      rows.push({ label: 'Distância', text: `${n(elements.distance)}${units.length}` });
      rows.push({ label: 'Excentricidade', text: n(elements.e) });
      if (elements.bound) {
        rows.push({ label: 'Semieixo maior', text: `${n(elements.a)}${units.length}` });
        rows.push({ label: 'Período', text: `${n(elements.period)}${units.time}` });
        rows.push({ label: 'Menor distância', text: `${n(elements.periapsis)}${units.length}` });
        rows.push({ label: 'Maior distância', text: `${n(elements.apoapsis)}${units.length}` });
      } else {
        rows.push({ label: 'Trajetória', text: 'de escape' });
        rows.push({ label: 'Menor distância', text: `${n(elements.periapsis)}${units.length}` });
      }
      notes.push('Órbita prevista pelo problema de dois corpos; a atração dos demais corpos não entra.');
    }
  }
  if (units.generic) notes.push('Valores nas unidades do cenário.');
  return {
    title: frame.ids[i],
    kind: KIND_LABELS[kindName(frame.kinds[i])],
    color: bodyColor(frame.kinds[i], owner),
    rows,
    notes,
  };
}

/**
 * Rótulo curto da prévia do estilingue: corpo dominante, excentricidade e período, ou escape.
 *
 * @param primaryId corpo dominante; `null` quando não há.
 */
export function previewLabel(primaryId: string | null, elements: OrbitalElements | null, units: Units): string {
  if (primaryId === null) return 'sem corpo dominante';
  if (!elements) return `queda em ${primaryId}`;
  if (!elements.bound) return `escapa de ${primaryId}`;
  return `em torno de ${primaryId} · e = ${n(elements.e)} · período ${n(elements.period)}${units.time}`;
}
