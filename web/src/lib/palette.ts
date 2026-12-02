/** Nome do tipo de corpo. */
export type KindName = 'STAR' | 'PLANET' | 'MOON' | 'ASTEROID' | 'BLACK_HOLE';

/** Cores dos workers, pelo índice estável atribuído pelo coordenador (0 a 7). */
export const WORKER_COLORS = ['#4E79A7', '#F28E2B', '#59A14F', '#E15759', '#B07AA1', '#76B7B2', '#EDC948', '#FF9DA7'];

/** Cores por tipo de corpo, usadas quando o corpo não tem worker dono. */
export const KIND_COLORS: Record<KindName, string> = {
  STAR: '#FFD166',
  PLANET: '#8EC5FF',
  MOON: '#C9D1D9',
  ASTEROID: '#9C8F80',
  BLACK_HOLE: '#111111',
};

/** Raio mínimo na tela, em pixels, para cada tipo continuar visível com o zoom afastado. */
export const MIN_RADIUS_PX: Record<KindName, number> = { STAR: 6, PLANET: 3, MOON: 2, ASTEROID: 1.5, BLACK_HOLE: 7 };

/** Nome em português de cada tipo. */
export const KIND_LABELS: Record<KindName, string> = {
  STAR: 'Estrela',
  PLANET: 'Planeta',
  MOON: 'Lua',
  ASTEROID: 'Asteroide',
  BLACK_HOLE: 'Buraco negro',
};

/** Fundo do canvas. */
export const BACKGROUND = '#0B1020';

const KIND_BY_NUMBER: Record<number, KindName> = { 1: 'STAR', 2: 'PLANET', 3: 'MOON', 4: 'ASTEROID', 5: 'BLACK_HOLE' };

/** Nome do tipo pelo número usado no contrato (`BodyKind` do protobuf); desconhecido vira asteroide. */
export function kindName(kind: number): KindName {
  return KIND_BY_NUMBER[kind] ?? 'ASTEROID';
}

/**
 * Cor de preenchimento de um corpo: a do worker dono ou, sem dono, a do tipo.
 *
 * @param owner índice de cor do worker dono, ou -1.
 */
export function bodyColor(kind: number, owner: number): string {
  if (owner >= 0) return WORKER_COLORS[owner % WORKER_COLORS.length];
  return KIND_COLORS[kindName(kind)];
}
