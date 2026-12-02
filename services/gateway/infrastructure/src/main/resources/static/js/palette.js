/** Cores dos workers, pelo índice estável atribuído pelo coordenador (0 a 7). */
export const WORKER_COLORS = [
  '#4E79A7', '#F28E2B', '#59A14F', '#E15759',
  '#B07AA1', '#76B7B2', '#EDC948', '#FF9DA7',
];

/** Cores por tipo de corpo, usadas quando o corpo não tem worker dono. */
export const KIND_COLORS = {
  STAR: '#FFD166',
  PLANET: '#8EC5FF',
  MOON: '#C9D1D9',
  ASTEROID: '#9C8F80',
  BLACK_HOLE: '#111111',
};

/** Nome do tipo pelo número usado no contrato (`BodyKind` do protobuf). */
export const KIND_NAMES = { 1: 'STAR', 2: 'PLANET', 3: 'MOON', 4: 'ASTEROID', 5: 'BLACK_HOLE' };

/** Raio mínimo na tela, em pixels, para cada tipo continuar visível com o zoom afastado. */
export const MIN_RADIUS_PX = { STAR: 6, PLANET: 3, MOON: 2, ASTEROID: 1.5, BLACK_HOLE: 7 };

/** Fundo do canvas. */
export const BACKGROUND = '#0B1020';

/**
 * Cor de preenchimento de um corpo.
 *
 * @param {number} kind número do tipo no contrato.
 * @param {number} owner índice de cor do worker dono, ou -1 se não houver.
 * @returns {string} cor CSS.
 */
export function bodyColor(kind, owner) {
  if (owner >= 0) return WORKER_COLORS[owner % WORKER_COLORS.length];
  return KIND_COLORS[KIND_NAMES[kind]] ?? KIND_COLORS.ASTEROID;
}
