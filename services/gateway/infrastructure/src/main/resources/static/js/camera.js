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
 * Enquadra todos os corpos com o centro de massa no meio da tela.
 *
 * Centralizar no meio da caixa que envolve os corpos deslocaria o sistema: os planetas começam em
 * ângulos sorteados, e um planeta distante de um lado só puxaria o centro da caixa para longe do Sol.
 * O zoom é escolhido pela maior distância de um corpo ao centro de massa, em cada eixo.
 *
 * @param {number[]} xs posições x.
 * @param {number[]} ys posições y.
 * @param {number[]} masses massas, na mesma ordem.
 */
export function fit(camera, xs, ys, masses, width, height, margin = 0.1) {
  if (xs.length === 0) return;
  let totalMass = 0;
  let mx = 0;
  let my = 0;
  for (let i = 0; i < xs.length; i += 1) {
    totalMass += masses[i];
    mx += masses[i] * xs[i];
    my += masses[i] * ys[i];
  }
  camera.cx = mx / totalMass;
  camera.cy = my / totalMass;
  let reachX = 1e-9;
  let reachY = 1e-9;
  for (let i = 0; i < xs.length; i += 1) {
    reachX = Math.max(reachX, Math.abs(xs[i] - camera.cx));
    reachY = Math.max(reachY, Math.abs(ys[i] - camera.cy));
  }
  const usable = 1 - 2 * margin;
  camera.scale = Math.min((width * usable) / (2 * reachX), (height * usable) / (2 * reachY));
}
