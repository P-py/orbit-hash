import { bodyColor, KIND_NAMES } from './palette.js';
import { referenceBody } from './orbit.js';

const KIND_LABELS = {
  STAR: 'Estrela',
  PLANET: 'Planeta',
  MOON: 'Lua',
  ASTEROID: 'Asteroide',
  BLACK_HOLE: 'Buraco negro',
};
const SOLAR_UNITS = { length: ' UA', time: ' anos', speed: ' UA/ano', mass: ' M☉', generic: false };
const SCENARIO_UNITS = { length: '', time: '', speed: '', mass: '', generic: true };
const decimal = new Intl.NumberFormat('pt-BR', { maximumSignificantDigits: 4 });

/**
 * Unidades de exibição do cenário: UA, anos e massas solares no Sistema Solar; nos demais, os valores
 * vão sem unidade (unidades do próprio cenário).
 *
 * @param {string | null} scenarioId cenário carregado.
 * @returns {object} sufixos de comprimento, tempo, velocidade e massa.
 */
export function unitsFor(scenarioId) {
  return scenarioId === 'sistema-solar' ? SOLAR_UNITS : SCENARIO_UNITS;
}

/**
 * Número com 4 algarismos significativos em português; notação científica para valores muito pequenos
 * ou muito grandes.
 *
 * @returns {string} texto do número.
 */
export function formatNumber(value) {
  if (!Number.isFinite(value)) return '∞';
  const magnitude = Math.abs(value);
  if (magnitude !== 0 && (magnitude < 1e-3 || magnitude >= 1e5)) return value.toExponential(2).replace('.', ',');
  return decimal.format(value);
}

/**
 * Conteúdo do cartão de um corpo: título, cor e linhas de informação.
 *
 * @param {object} frame quadro atual.
 * @param {object} analysis resultado de `analyzeBody`.
 * @param {object} units resultado de [unitsFor].
 * @returns {{ title: string, color: string, rows: {label: string, text: string, color?: string}[], notes: string[] }}
 */
export function describeBody(frame, analysis, units) {
  const i = analysis.index;
  const kind = KIND_NAMES[frame.kinds[i]];
  const reference = referenceBody(frame);
  const owner = frame.owner[i];
  const n = formatNumber;
  const rows = [{ label: 'Tipo', text: KIND_LABELS[kind] ?? kind }];
  const relative = reference && reference.index !== i ? ` (${n(frame.m[i] / reference.m)} × estrela principal)` : '';
  rows.push({ label: 'Massa', text: `${n(frame.m[i])}${units.mass}${relative}` });
  rows.push({ label: 'Raio', text: `${n(frame.r[i])}${units.length}` });
  rows.push({ label: 'Posição', text: `(${n(frame.x[i])}; ${n(frame.y[i])})${units.length}` });
  rows.push({ label: 'Velocidade', text: `${n(Math.hypot(frame.vx[i], frame.vy[i]))}${units.speed}` });
  rows.push(owner < 0 ? { label: 'Worker', text: 'nenhum' } : { label: 'Worker', text: '', color: bodyColor(frame.kinds[i], owner) });
  const notes = [];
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
  return { title: frame.ids[i], color: bodyColor(frame.kinds[i], owner), rows, notes };
}

/**
 * Cartão de informações do corpo selecionado, sobre o canvas.
 *
 * @param {HTMLElement} card elemento do cartão, com `[data-title]`, `[data-swatch]`, `dl`, `[data-notes]` e os
 *   botões `[data-close]` e `[data-remove]`.
 * @param {() => void} onClose chamado quando o usuário fecha o cartão.
 * @param {() => void} onRemove chamado quando o usuário pede para remover o corpo.
 * @returns {{ show: (description: object) => void, hide: () => void }} controle do cartão.
 */
export function createBodyPanel(card, onClose, onRemove) {
  const title = card.querySelector('[data-title]');
  const swatch = card.querySelector('[data-swatch]');
  const list = card.querySelector('dl');
  const notes = card.querySelector('[data-notes]');
  card.querySelector('[data-close]').addEventListener('click', onClose);
  card.querySelector('[data-remove]').addEventListener('click', onRemove);
  return {
    show(description) {
      title.textContent = description.title;
      swatch.style.background = description.color;
      list.replaceChildren(...description.rows.flatMap(row));
      notes.replaceChildren(...description.notes.map((text) => Object.assign(document.createElement('p'), { textContent: text })));
      card.hidden = false;
    },
    hide() {
      card.hidden = true;
    },
  };
}

function row({ label, text, color }) {
  const term = document.createElement('dt');
  term.textContent = label;
  const value = document.createElement('dd');
  if (color) {
    const chip = document.createElement('span');
    chip.className = 'swatch';
    chip.style.background = color;
    value.append(chip);
  }
  value.append(text);
  return [term, value];
}
