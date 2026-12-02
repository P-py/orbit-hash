import { Button, Group, Select, Stack, Text, Title } from '@mantine/core';
import { modals } from '@mantine/modals';
import { useEffect, useState } from 'react';
import type { ScenarioSummary, UniverseStatus } from '../contract/messages.ts';
import { getJson, postJson } from '../lib/api.ts';
import { pauseButtonFor } from '../lib/universe.ts';
import { notify } from '../services/session.ts';
import { useUi } from '../state/ui.ts';

function confirmLoad(title: string, message: string, label: string, onConfirm: () => void) {
  modals.openConfirmModal({
    title,
    children: <Text size="sm">{message}</Text>,
    labels: { confirm: label, cancel: 'Cancelar' },
    confirmProps: { color: 'red' },
    onConfirm,
  });
}

/**
 * Painel Universo: escolha e carga de cenário, reinício do cenário atual e pausa.
 *
 * Carregar e reiniciar trocam o universo de todos os usuários conectados, por isso pedem confirmação.
 */
export function UniversePanel() {
  const scenarioId = useUi((state) => state.scenarioId);
  const setScenario = useUi((state) => state.setScenario);
  const runState = useUi((state) => state.summary?.runState ?? null);
  const [scenarios, setScenarios] = useState<ScenarioSummary[]>([]);
  const [chosen, setChosen] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const picked = chosen ?? scenarioId;
  const pickedScenario = scenarios.find((scenario) => scenario.id === picked);
  const nameOf = (id: string | null) => scenarios.find((scenario) => scenario.id === id)?.name ?? id ?? '';
  const pause = pauseButtonFor(runState);

  useEffect(() => {
    Promise.all([getJson<ScenarioSummary[]>('/api/scenarios'), getJson<UniverseStatus>('/api/universe/status')])
      .then(([list, status]) => {
        setScenarios(list);
        setScenario(status.scenarioId);
      })
      .catch(() => notify('Não foi possível carregar a lista de cenários', 'red'));
  }, [setScenario]);

  async function run(request: () => Promise<unknown>) {
    setBusy(true);
    try {
      await request();
      setChosen(null);
    } catch (error) {
      notify((error as Error).message, 'red');
    } finally {
      setBusy(false);
    }
  }

  function load(id: string, title: string, message: string, label: string) {
    confirmLoad(title, message, label, () => run(() => postJson('/api/universe/scenario', { scenarioId: id })));
  }

  return (
    <Stack gap="xs">
      <Title order={6} c="dimmed" tt="uppercase">
        Universo
      </Title>
      <Select
        aria-label="Cenário"
        data={scenarios.map((scenario) => ({ value: scenario.id, label: scenario.name }))}
        value={picked}
        onChange={setChosen}
        allowDeselect={false}
        comboboxProps={{ withinPortal: true }}
      />
      {pickedScenario && (
        <Text size="xs" c="dimmed">
          {pickedScenario.description}
        </Text>
      )}
      <Group grow gap="xs">
        <Button
          size="xs"
          disabled={busy || !picked}
          onClick={() =>
            picked &&
            load(
              picked,
              'Carregar cenário',
              `Carregar "${nameOf(picked)}"? O universo atual será substituído para todos os usuários conectados.`,
              'Carregar',
            )
          }
        >
          Carregar
        </Button>
        <Button
          size="xs"
          variant="default"
          disabled={busy || !scenarioId}
          onClick={() =>
            scenarioId &&
            load(
              scenarioId,
              'Reiniciar cenário',
              `Reiniciar "${nameOf(scenarioId)}" do zero? Os corpos criados serão perdidos para todos.`,
              'Reiniciar',
            )
          }
        >
          Reiniciar
        </Button>
      </Group>
      <Button
        size="xs"
        variant="default"
        disabled={busy || pause.action === null}
        onClick={() => pause.action && run(() => postJson(`/api/universe/${pause.action}`))}
      >
        {pause.label}
      </Button>
    </Stack>
  );
}
