import { Stack, Text } from '@mantine/core';
import { useEffect, useState } from 'react';
import { visibleDepartures, workerLoads } from '../lib/cluster.ts';
import { useUi } from '../state/ui.ts';
import { WorkerCard } from './WorkerCard.tsx';

/** Atualiza o relógio do painel para os cartões de quem saiu sumirem depois de 3 s. */
const CLOCK_MS = 500;

/** Painel do cluster: um cartão por worker no anel e, por 3 s, os que acabaram de sair. */
export function ClusterPanel() {
  const cluster = useUi((state) => state.cluster);
  const metrics = useUi((state) => state.metrics);
  const [now, setNow] = useState(() => performance.now());

  useEffect(() => {
    const timer = setInterval(() => setNow(performance.now()), CLOCK_MS);
    return () => clearInterval(timer);
  }, []);

  const loads = workerLoads(cluster.workers, metrics?.computeMsByWorker);
  const departures = visibleDepartures(cluster, now);

  return (
    <Stack gap="xs">
      {cluster.workers.length === 0 && departures.length === 0 && (
        <Text size="xs" c="dimmed">
          Nenhum worker no anel: o universo espera.
        </Text>
      )}
      {cluster.workers.map((worker, i) => (
        <WorkerCard key={worker.workerId} worker={worker} load={loads[i]} />
      ))}
      {departures.map(({ worker, reason }) => (
        <WorkerCard key={`saiu-${worker.workerId}`} worker={worker} departure={reason} />
      ))}
    </Stack>
  );
}
