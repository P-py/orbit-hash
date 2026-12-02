/**
 * Envia um POST à API do gateway e devolve a resposta em JSON.
 *
 * @param {string} url caminho da API.
 * @param {object} [body] corpo JSON; ausente para pedidos sem corpo.
 * @returns {Promise<object>} resposta do gateway.
 * @throws {Error} com a mensagem do gateway (`{"error","message"}`) quando o status não é 2xx.
 */
export async function postJson(url, body) {
  const response = await fetch(url, {
    method: 'POST',
    headers: body === undefined ? {} : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const payload = await response.json().catch(() => null);
  if (!response.ok) throw new Error(payload?.message ?? `O gateway respondeu ${response.status}`);
  return payload;
}

/**
 * Texto e disponibilidade do botão de pausa para a situação do universo.
 *
 * @param {string | null} state situação do último quadro (`RUNNING`, `PAUSED`…).
 * @returns {{ label: string, action: 'pause' | 'resume' | null }} `action` nula quando não há o que fazer.
 */
export function pauseButtonFor(state) {
  if (state === 'PAUSED') return { label: 'Retomar', action: 'resume' };
  if (state === 'RUNNING') return { label: 'Pausar', action: 'pause' };
  return { label: 'Pausar', action: null };
}

/**
 * Controles do universo na barra lateral: escolha e carga de cenário, reinício e pausa.
 *
 * Carregar e reiniciar trocam o universo de todos os usuários, por isso pedem confirmação.
 *
 * @param {object} options
 * @param {HTMLSelectElement} options.picker lista de cenários.
 * @param {HTMLElement} options.description descrição do cenário escolhido na lista.
 * @param {HTMLButtonElement} options.loadButton carrega o cenário escolhido.
 * @param {HTMLButtonElement} options.restartButton recarrega o cenário atual do zero.
 * @param {HTMLButtonElement} options.pauseButton pausa ou retoma.
 * @param {(text: string) => void} options.notify aviso discreto ao usuário.
 * @param {(question: string) => boolean} options.confirm pergunta de confirmação.
 * @param {(scenarioId: string) => void} options.onScenario chamado quando o cenário atual fica conhecido.
 */
export function createUniverseControls({
  picker, description, loadButton, restartButton, pauseButton, notify, confirm, onScenario,
}) {
  let scenarios = [];
  let currentId = null;
  let runState = null;
  let busy = false;

  function nameOf(id) {
    return scenarios.find((scenario) => scenario.id === id)?.name ?? id;
  }

  function render() {
    const chosen = scenarios.find((scenario) => scenario.id === picker.value);
    description.textContent = chosen?.description ?? '';
    const pause = pauseButtonFor(runState);
    pauseButton.textContent = pause.label;
    pauseButton.disabled = busy || pause.action === null;
    loadButton.disabled = busy || !chosen;
    restartButton.disabled = busy || currentId === null;
  }

  async function run(request) {
    busy = true;
    render();
    try {
      await request();
    } catch (error) {
      notify(error.message);
    } finally {
      busy = false;
      render();
    }
  }

  function load(scenarioId, question) {
    if (!confirm(question)) return;
    run(() => postJson('/api/universe/scenario', { scenarioId }));
  }

  function setCurrent(scenarioId) {
    currentId = scenarioId;
    picker.value = scenarioId;
    onScenario(scenarioId);
    render();
  }

  picker.addEventListener('change', render);
  loadButton.addEventListener('click', () => {
    const id = picker.value;
    load(id, `Carregar "${nameOf(id)}"? O universo atual será substituído para todos os usuários conectados.`);
  });
  restartButton.addEventListener('click', () => {
    load(currentId, `Reiniciar "${nameOf(currentId)}" do zero? Os corpos criados serão perdidos para todos.`);
  });
  pauseButton.addEventListener('click', () => {
    const { action } = pauseButtonFor(runState);
    if (action) run(() => postJson(`/api/universe/${action}`));
  });

  return {
    /** Busca a lista de cenários e o cenário atual. */
    async refresh() {
      try {
        const [list, status] = await Promise.all([
          fetch('/api/scenarios').then((response) => (response.ok ? response.json() : [])),
          fetch('/api/universe/status').then((response) => (response.ok ? response.json() : null)),
        ]);
        scenarios = list;
        picker.replaceChildren(...scenarios.map((scenario) => new Option(scenario.name, scenario.id)));
        if (status?.scenarioId) setCurrent(status.scenarioId);
        else render();
      } catch {
        notify('Não foi possível carregar a lista de cenários');
      }
    },

    /** Registra o cenário carregado (evento `universe.scenario-loaded`). */
    setScenario: setCurrent,

    /** Atualiza o botão de pausa com a situação do último quadro; só mexe no DOM quando ela muda. */
    setRunState(state) {
      if (state === runState) return;
      runState = state;
      render();
    },
  };
}
