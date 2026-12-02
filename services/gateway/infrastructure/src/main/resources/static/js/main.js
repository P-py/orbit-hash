import { connect } from './connection.js';
import { acceptFrame, createStore } from './store.js';
import { createCamera, fit, pan, zoomAt } from './camera.js';
import { render } from './renderer.js';

const ZOOM_STEP = 1.15;
const STALE_AFTER_MS = 3000;
const STATE_LABELS = {
  RUNNING: 'rodando',
  PAUSED: 'pausado',
  WAITING_FOR_WORKERS: 'sem workers',
  BENCHMARKING: 'benchmark',
};

const canvas = document.getElementById('universe');
const context = canvas.getContext('2d');
const store = createStore();
const camera = createCamera();
const number = new Intl.NumberFormat('pt-BR');
const decimal = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
let framed = false;
let drag = null;

function size() {
  return { width: canvas.clientWidth, height: canvas.clientHeight };
}

function resize() {
  const ratio = window.devicePixelRatio || 1;
  const { width, height } = size();
  canvas.width = Math.round(width * ratio);
  canvas.height = Math.round(height * ratio);
  context.setTransform(ratio, 0, 0, ratio, 0, 0);
}

function reframe() {
  if (!store.current) return;
  const { width, height } = size();
  const { frame } = store.current;
  fit(camera, frame.x, frame.y, frame.m, width, height);
}

function onMessage(message) {
  if (message.type === 'welcome') {
    store.gatewayId = message.gatewayId;
  } else if (message.type === 'state') {
    acceptFrame(store, message, performance.now());
    if (!framed) {
      reframe();
      framed = true;
    }
  }
}

function onStatus(status) {
  store.connection = status;
}

function updateTopbar(now) {
  const dot = document.getElementById('connection-dot');
  dot.className = store.connection === 'aberta' ? 'dot ok' : 'dot error';
  document.getElementById('gateway-label').textContent =
    store.connection === 'aberta' ? (store.gatewayId ?? 'conectado') : 'reconectando…';
  const current = store.current;
  if (!current) return;
  const stale = now - current.receivedAt > STALE_AFTER_MS;
  const frame = current.frame;
  document.getElementById('state').textContent = stale ? 'sem quadros recentes' : (STATE_LABELS[frame.state] ?? frame.state);
  document.getElementById('tick').textContent = number.format(frame.tick);
  document.getElementById('sim-time').textContent = decimal.format(frame.simTime);
  document.getElementById('body-count').textContent = number.format(frame.ids.length);
}

function loop(now) {
  const { width, height } = size();
  render(context, store, camera, width, height, now);
  updateTopbar(now);
  requestAnimationFrame(loop);
}

canvas.addEventListener('wheel', (event) => {
  event.preventDefault();
  const { width, height } = size();
  const factor = event.deltaY < 0 ? ZOOM_STEP : 1 / ZOOM_STEP;
  zoomAt(camera, factor, event.offsetX, event.offsetY, width, height);
}, { passive: false });

canvas.addEventListener('pointerdown', (event) => {
  if (event.button !== 1 && event.button !== 2) return;
  drag = { x: event.clientX, y: event.clientY };
  canvas.setPointerCapture(event.pointerId);
});

canvas.addEventListener('pointermove', (event) => {
  if (!drag) return;
  pan(camera, event.clientX - drag.x, event.clientY - drag.y);
  drag = { x: event.clientX, y: event.clientY };
});

canvas.addEventListener('pointerup', () => {
  drag = null;
});

canvas.addEventListener('contextmenu', (event) => event.preventDefault());

window.addEventListener('keydown', (event) => {
  if (event.key === 'f' || event.key === 'F') reframe();
});

window.addEventListener('resize', resize);

resize();
const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
connect({ url: `${scheme}://${location.host}/ws`, onMessage, onStatus });
requestAnimationFrame(loop);
