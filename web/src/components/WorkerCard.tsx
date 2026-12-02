import { Badge, Button, ColorSwatch, Group, Paper, Popover, Progress, Slider, Stack, Text } from '@mantine/core';
import { modals } from '@mantine/modals';
import { useState } from 'react';
import type { WorkerView } from '../contract/messages.ts';
import { type WorkerLoad, shortWorkerId } from '../lib/cluster.ts';
import { formatNumber } from '../lib/format.ts';
import { WORKER_COLORS } from '../lib/palette.ts';
import { crashWorker, setWorkerDelay } from '../services/faults.ts';

/** Prazo de `ComputeForces` no coordenador: acima dele, o worker lento é tratado como morto. */
const COMPUTE_DEADLINE_MS = 2500;
const DELAY_MARKS = [
  { value: 0, label: '0' },
  { value: 1000, label: '1 s' },
  { value: 2000, label: '2 s' },
  { value: COMPUTE_DEADLINE_MS },
  { value: 3000, label: '3 s' },
];

function DelayControl({ worker }: { worker: WorkerView }) {
  const [opened, setOpened] = useState(false);
  const [delayMs, setDelayMs] = useState(worker.artificialDelayMs);

  function open() {
    setDelayMs(worker.artificialDelayMs);
    setOpened(true);
  }

  function apply() {
    setOpened(false);
    void setWorkerDelay(worker.workerId, delayMs);
  }

  return (
    <Popover opened={opened} onChange={setOpened} width={240} position="left" withArrow trapFocus>
      <Popover.Target>
        <Button size="compact-xs" variant="light" color="yellow" onClick={() => (opened ? setOpened(false) : open())}>
          Lento
        </Button>
      </Popover.Target>
      <Popover.Dropdown>
        <Stack gap="md">
          <Text size="xs">
            Atraso antes de cada cálculo: <b>{delayMs} ms</b>
            {delayMs > COMPUTE_DEADLINE_MS && ' (acima do prazo: o worker será removido)'}
          </Text>
          <Slider
            min={0}
            max={3000}
            step={100}
            value={delayMs}
            onChange={setDelayMs}
            marks={DELAY_MARKS}
            label={(value) => `${value} ms`}
            thumbLabel="Atraso artificial"
          />
          <Text size="xs" c="dimmed" mt="xs">
            O prazo de cálculo do coordenador é de {(COMPUTE_DEADLINE_MS / 1000).toLocaleString('pt-BR')} s (a marca entre 2 s e 3 s).
          </Text>
          <Button size="xs" onClick={apply}>
            Aplicar
          </Button>
        </Stack>
      </Popover.Dropdown>
    </Popover>
  );
}

function confirmCrash(worker: WorkerView) {
  modals.openConfirmModal({
    title: `Derrubar ${shortWorkerId(worker.workerId)}?`,
    children: (
      <Text size="sm">
        O processo do worker termina na hora. Os corpos dele passam para os demais workers, e o anel é redesenhado.
        Para repor o worker, use <code>scripts/scale-workers</code>.
      </Text>
    ),
    labels: { confirm: 'Derrubar', cancel: 'Cancelar' },
    confirmProps: { color: 'red' },
    onConfirm: () => void crashWorker(worker.workerId),
  });
}

/**
 * Cartão de um worker no painel do cluster: cor, id curto, endereço, corpos atribuídos, barra de tempo
 * (vermelha no mais lento) e os botões de falha. Com [departure], o cartão fica cinza, com o motivo da
 * saída e sem botões.
 */
export function WorkerCard({ worker, load, departure }: { worker: WorkerView; load?: WorkerLoad; departure?: string }) {
  const color = worker.colorIndex >= 0 ? WORKER_COLORS[worker.colorIndex % WORKER_COLORS.length] : 'gray';

  return (
    <Paper
      withBorder
      p="xs"
      radius="sm"
      data-worker={worker.workerId}
      data-slowest={load?.slowest ? 'true' : undefined}
      style={{ borderLeft: `4px solid ${color}`, opacity: departure ? 0.5 : 1 }}
    >
      <Group justify="space-between" wrap="nowrap" gap="xs">
        <Group gap={6} wrap="nowrap">
          <ColorSwatch color={color} size={12} />
          <Text size="sm" fw={600} ff="monospace" title={worker.workerId}>
            {shortWorkerId(worker.workerId)}
          </Text>
          {worker.artificialDelayMs > 0 && !departure && (
            <Badge size="xs" color="yellow" variant="light">
              +{worker.artificialDelayMs} ms
            </Badge>
          )}
        </Group>
        <Text size="xs" c="dimmed">
          {worker.assignedBodies} corpos
        </Text>
      </Group>
      <Text size="xs" c="dimmed" ff="monospace">
        {worker.address}
      </Text>
      {departure ? (
        <Text size="xs" c="red.4" mt={4}>
          saiu: {departure}
        </Text>
      ) : (
        <Stack gap={4} mt={6}>
          <Progress value={(load?.fraction ?? 0) * 100} color={load?.slowest ? 'red' : color} size="sm" />
          <Text size="xs" c="dimmed">
            {formatNumber(load?.computeMs ?? worker.lastComputeMs)} ms de cálculo
            {worker.artificialDelayMs > 0 && ` + ${worker.artificialDelayMs} ms de atraso`}
          </Text>
          <Group gap="xs" grow>
            <DelayControl worker={worker} />
            <Button size="compact-xs" variant="light" color="red" onClick={() => confirmCrash(worker)}>
              Derrubar
            </Button>
          </Group>
        </Stack>
      )}
    </Paper>
  );
}
