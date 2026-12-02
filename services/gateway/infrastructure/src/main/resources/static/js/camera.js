const MIN_SCALE = 1e-3;
const MAX_SCALE = 1e6;

/**
 * Câmera 2D: centro do mundo na tela e escala em pixels por unidade do cenário.
 *
 * @returns {{ cx: number, cy: number, scale: number }} câmera inicial.
 */
export function createCamera() {
  return { cx: 0, cy: 0, scale: 100 };
}

/**
 * Converte uma posição do mundo em pixels da tela (o eixo y cresce para cima no mundo).
 *
 * @returns {[number, number]} posição na tela.
 */
export function worldToScreen(camera, x, y, width, height) {
  return [width / 2 + (x - camera.cx) * camera.scale, height / 2 - (y - camera.cy) * camera.scale];
}

/**
 * Converte pixels da tela numa posição do mundo.
 *
 * @returns {[number, number]} posição no mundo.
 */
export function screenToWorld(camera, sx, sy, width, height) {
  return [camera.cx + (sx - width / 2) / camera.scale, camera.cy - (sy - height / 2) / camera.scale];
}

/**
 * Aproxima ou afasta mantendo fixo o ponto do mundo sob o ponteiro.
 *
 * @param {number} factor maior que 1 aproxima, menor que 1 afasta.
 */
export function zoomAt(camera, factor, sx, sy, width, height) {
  const [wx, wy] = screenToWorld(camera, sx, sy, width, height);
  camera.scale = Math.min(MAX_SCALE, Math.max(MIN_SCALE, camera.scale * factor));
  const [nx, ny] = screenToWorld(camera, sx, sy, width, height);
  camera.cx += wx - nx;
  camera.cy += wy - ny;
}

/** Desloca a câmera por um arraste de (dx, dy) pixels. */
export function pan(camera, dx, dy) {
  camera.cx -= dx / camera.scale;
  camera.cy += dy / camera.scale;
}

/**
 * Enquadra todos os corpos, com margem.
 *
 * @param {number[]} xs posições x.
 * @param {number[]} ys posições y.
 */
export function fit(camera, xs, ys, width, height, margin = 0.1) {
  if (xs.length === 0) return;
  const minX = Math.min(...xs);
  const maxX = Math.max(...xs);
  const minY = Math.min(...ys);
  const maxY = Math.max(...ys);
  camera.cx = (minX + maxX) / 2;
  camera.cy = (minY + maxY) / 2;
  const spanX = Math.max(maxX - minX, 1e-9);
  const spanY = Math.max(maxY - minY, 1e-9);
  const usable = 1 - 2 * margin;
  camera.scale = Math.min((width * usable) / spanX, (height * usable) / spanY);
}
