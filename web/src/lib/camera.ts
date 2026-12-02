const MIN_SCALE = 1e-3;
const MAX_SCALE = 1e6;

/**
 * Câmera 2D: ponto do mundo no centro da tela e escala.
 *
 * @property scale pixels por unidade de comprimento do cenário.
 */
export interface Camera {
  cx: number;
  cy: number;
  scale: number;
}

/** Tamanho da área de desenho, em pixels CSS. */
export interface Viewport {
  width: number;
  height: number;
}

/** Câmera inicial: origem no centro, 100 pixels por unidade. */
export function createCamera(): Camera {
  return { cx: 0, cy: 0, scale: 100 };
}

/** Converte uma posição do mundo em pixels da tela (o eixo y cresce para cima no mundo). */
export function worldToScreen(camera: Camera, view: Viewport, x: number, y: number): [number, number] {
  return [view.width / 2 + (x - camera.cx) * camera.scale, view.height / 2 - (y - camera.cy) * camera.scale];
}

/** Converte pixels da tela numa posição do mundo. */
export function screenToWorld(camera: Camera, view: Viewport, sx: number, sy: number): [number, number] {
  return [camera.cx + (sx - view.width / 2) / camera.scale, camera.cy - (sy - view.height / 2) / camera.scale];
}

/**
 * Aproxima ou afasta mantendo fixo o ponto do mundo sob o ponteiro; altera a câmera no próprio lugar.
 *
 * @param factor maior que 1 aproxima, menor que 1 afasta.
 */
export function zoomAt(camera: Camera, view: Viewport, factor: number, sx: number, sy: number): void {
  const [wx, wy] = screenToWorld(camera, view, sx, sy);
  camera.scale = Math.min(MAX_SCALE, Math.max(MIN_SCALE, camera.scale * factor));
  const [nx, ny] = screenToWorld(camera, view, sx, sy);
  camera.cx += wx - nx;
  camera.cy += wy - ny;
}

/** Desloca a câmera por um arraste de (dx, dy) pixels; altera a câmera no próprio lugar. */
export function pan(camera: Camera, dx: number, dy: number): void {
  camera.cx -= dx / camera.scale;
  camera.cy += dy / camera.scale;
}

/**
 * Enquadra todos os corpos com o centro de massa no meio da tela; sem corpos, volta à câmera inicial.
 *
 * Centralizar no meio da caixa que envolve os corpos deslocaria o sistema: os planetas começam em
 * ângulos sorteados, e um planeta distante de um lado só puxaria o centro da caixa para longe do Sol.
 * O zoom é escolhido pela maior distância de um corpo ao centro de massa, em cada eixo.
 *
 * @param margin fração da tela deixada livre em cada borda.
 */
export function fit(camera: Camera, view: Viewport, xs: number[], ys: number[], masses: number[], margin = 0.1): void {
  if (xs.length === 0) {
    Object.assign(camera, createCamera());
    return;
  }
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
  camera.scale = Math.min((view.width * usable) / (2 * reachX), (view.height * usable) / (2 * reachY));
}

/**
 * Barra de escala: o maior comprimento "redondo" (1, 2 ou 5 × 10ⁿ unidades) que cabe em `maxPx` pixels.
 *
 * @returns comprimento no mundo e tamanho na tela.
 */
export function scaleBar(scale: number, maxPx: number): { length: number; px: number } {
  const limit = maxPx / scale;
  const power = 10 ** Math.floor(Math.log10(limit));
  const length = [5, 2, 1].map((step) => step * power).find((candidate) => candidate <= limit) ?? power;
  return { length, px: length * scale };
}
