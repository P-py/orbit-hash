import { connect } from './connection.js';
import { acceptFrame, createStore } from './store.js';
import { createCamera, fit, pan, zoomAt } from './camera.js';
import { clearCanvas, drawBodies } from './renderer.js';
import { clearTrails, createTrails, drawTrails, MAX_TRAIL_BODIES, recordFrame } from './trails.js';
import { createToolController, TOOLS } from './tools.js';
import { createEventsFeed } from './events-feed.js';
import { analyzeBody } from './orbit.js';
import { createBodyPanel, describeBody, unitsFor } from './body-panel.js';
import { createUniverseControls } from './universe-controls.js';
import { drawSelection } from './selection.js';

const ZOOM_STEP = 1.15;
const STALE_AFTER_MS = 3000;
const NOTICE_MS = 2500;
const NICKNAME_KEY = 'orbithash.nickname';
const STATE_LABELS = {
  RUNNING: 'rodando',
  PAUSED: 'pausado',
  WAITING_FOR_WORKERS: 'sem workers',
  BENCHMARKING: 'benchmark',
};
const TOOL_HELP = {
  SELECT: 'Clique num corpo para ver as informações e a órbita prevista. Esc fecha.',
  PUSH: 'Clique num corpo e arraste: a seta é o empurrão (variação de velocidade).',
  SPAWN: 'Pressione onde o corpo vai nascer e arraste: a seta é a velocidade inicial. ' +
    'Cem pixels de seta dão a velocidade de uma órbita circular naquele ponto ' +
    '(sem estrela, cem pixels por unidade de tempo).',
};

const canvas = document.getElementById('universe');
const context = canvas.getContext('2d');
const nicknameInput = document.getElementById('nickname');
const massInput = document.getElementById('mass');
const noticeElement = document.getElementById('notice');
const store = createStore();
const camera = createCamera();
const number = new Intl.NumberFormat('pt-BR');
const decimal = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const feed = createEventsFeed(document.getElementById('events'));
const trails = createTrails();
let framed = false;
let drag = null;
let noticeTimer = null;
let connection = null;
let selectedId = null;
let analysis = null;
let units = unitsFor(null);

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
  if (frame.ids.length === 0) Object.assign(camera, createCamera());
  else fit(camera, frame.x, frame.y, frame.m, width, height);
}

function notify(text) {
  noticeElement.textContent = text;
  noticeElement.classList.add('visible');
  clearTimeout(noticeTimer);
  noticeTimer = setTimeout(() => noticeElement.classList.remove('visible'), NOTICE_MS);
}

function send(message) {
  if (!connection.send(message)) notify('Sem conexão com o gateway');
}

function sendHello() {
  const nickname = nicknameInput.value.trim();
  if (nickname) send({ type: 'hello', nickname });
}

function removeSelected() {
  if (selectedId === null) return;
  send({ type: 'remove', bodyId: selectedId });
}

const panel = createBodyPanel(document.getElementById('body-card'), () => select(null), removeSelected);

function refreshSelection() {
  const index = selectedId === null || !store.current ? undefined : store.current.indexById.get(selectedId);
  if (index === undefined) {
    selectedId = null;
    analysis = null;
    panel.hide();
    return;
  }
  analysis = analyzeBody(store.current.frame, index);
  panel.show(describeBody(store.current.frame, analysis, units));
}

function select(bodyId) {
  selectedId = bodyId;
  refreshSelection();
}

const controls = createUniverseControls({
  picker: document.getElementById('scenario'),
  description: document.getElementById('scenario-description'),
  loadButton: document.getElementById('load-scenario'),
  restartButton: document.getElementById('restart'),
  pauseButton: document.getElementById('pause'),
  notify,
  confirm: (question) => window.confirm(question),
  onScenario: (scenarioId) => {
    units = unitsFor(scenarioId);
  },
});

const tools = createToolController({ store, camera, size, send, notify, select });

function updateToolPanel() {
  const relative = tools.relativeMass();
  massInput.disabled = relative === null;
  document.getElementById('mass-value').textContent =
    relative === null ? '—' : `${relative.toExponential(1).replace('.', ',')} × estrela principal`;
  document.getElementById('tool-help').textContent = TOOL_HELP[tools.state.toolId] ?? TOOL_HELP.SPAWN;
}

function onMessage(message) {
  if (message.type === 'welcome') {
    store.gatewayId = message.gatewayId;
    sendHello();
  } else if (message.type === 'state') {
    // O tick só volta quando o universo foi trocado (cenário carregado ou reiniciado): o quadro anterior
    // é de outro universo e não serve para interpolar, e a câmera precisa reenquadrar o novo.
    if (store.current && message.tick < store.current.frame.tick) {
      store.current = null;
      framed = false;
    }
    acceptFrame(store, message, performance.now());
    recordFrame(trails, message);
    refreshSelection();
    if (!framed) {
      reframe();
      framed = true;
    }
  } else if (message.type === 'event') {
    feed.add(message);
    if (message.key === 'universe.scenario-loaded') {
      clearTrails(trails);
      select(null);
      controls.setScenario(message.data.scenarioId);
    }
  } else if (message.type === 'error') {
    notify(message.message);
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
  controls.setRunState(stale ? null : frame.state);
  document.getElementById('state').textContent = stale ? 'sem quadros recentes' : (STATE_LABELS[frame.state] ?? frame.state);
  document.getElementById('tick').textContent = number.format(frame.tick);
  document.getElementById('sim-time').textContent = decimal.format(frame.simTime);
  document.getElementById('body-count').textContent = number.format(frame.ids.length);
  document.getElementById('trails-note').hidden = frame.ids.length <= MAX_TRAIL_BODIES;
}

function loop(now) {
  const { width, height } = size();
  clearCanvas(context, width, height);
  drawTrails(context, trails, store, camera, width, height, now, selectedId);
  drawBodies(context, store, camera, width, height, now);
  drawSelection(context, store, camera, width, height, now, analysis);
  tools.draw(context, width, height, now);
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
  if (event.button === 0) {
    if (tools.pointerDown(event.offsetX, event.offsetY, performance.now())) canvas.setPointerCapture(event.pointerId);
    return;
  }
  if (event.button !== 1 && event.button !== 2) return;
  drag = { x: event.clientX, y: event.clientY };
  canvas.setPointerCapture(event.pointerId);
});

canvas.addEventListener('pointermove', (event) => {
  tools.pointerMove(event.offsetX, event.offsetY);
  if (!drag) return;
  pan(camera, event.clientX - drag.x, event.clientY - drag.y);
  drag = { x: event.clientX, y: event.clientY };
});

canvas.addEventListener('pointerup', (event) => {
  if (event.button === 0) tools.pointerUp(event.offsetX, event.offsetY);
  else drag = null;
});

canvas.addEventListener('pointercancel', () => {
  tools.cancel();
  drag = null;
});

canvas.addEventListener('contextmenu', (event) => event.preventDefault());

window.addEventListener('keydown', (event) => {
  if (event.target.matches('input:not([type=radio]):not([type=checkbox]):not([type=range]), select')) return;
  if (event.key === 'f' || event.key === 'F') reframe();
  if (event.key === 'Delete') removeSelected();
  if (event.key === 'Escape') {
    tools.cancel();
    select(null);
  }
});

document.getElementById('tools').addEventListener('change', (event) => {
  if (!(event.target.value in TOOLS)) return;
  tools.state.toolId = event.target.value;
  updateToolPanel();
});

massInput.addEventListener('input', () => {
  tools.state.slider = Number(massInput.value) / Number(massInput.max);
  updateToolPanel();
});

nicknameInput.addEventListener('change', () => {
  localStorage.setItem(NICKNAME_KEY, nicknameInput.value.trim());
  sendHello();
});

document.getElementById('trails').addEventListener('change', (event) => {
  trails.enabled = event.target.checked;
});

window.addEventListener('resize', resize);

nicknameInput.value = localStorage.getItem(NICKNAME_KEY) || `Visitante ${Math.floor(100 + Math.random() * 900)}`;
tools.state.slider = Number(massInput.value) / Number(massInput.max);
updateToolPanel();
controls.refresh();
resize();
const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
connection = connect({ url: `${scheme}://${location.host}/ws`, onMessage, onStatus });
requestAnimationFrame(loop);
