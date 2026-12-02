import { Stack, Switch, Text, Title } from '@mantine/core';
import { MAX_TRAIL_BODIES } from '../lib/trails.ts';
import { useUi } from '../state/ui.ts';

/** Opções de exibição: cor por worker (senão, cor por tipo) e rastros (desligados sozinhos com muitos corpos). */
export function DisplayPanel() {
  const colorByWorker = useUi((state) => state.colorByWorker);
  const setColorByWorker = useUi((state) => state.setColorByWorker);
  const trailsEnabled = useUi((state) => state.trailsEnabled);
  const setTrailsEnabled = useUi((state) => state.setTrailsEnabled);
  const tooMany = useUi((state) => (state.summary?.bodyCount ?? 0) > MAX_TRAIL_BODIES);

  return (
    <Stack gap="xs">
      <Title order={6} c="dimmed" tt="uppercase">
        Exibição
      </Title>
      <Switch
        label="Cor por worker"
        checked={colorByWorker}
        onChange={(event) => setColorByWorker(event.currentTarget.checked)}
      />
      <Switch label="Rastros" checked={trailsEnabled} onChange={(event) => setTrailsEnabled(event.currentTarget.checked)} />
      {tooMany && (
        <Text size="xs" c="dimmed">
          Desligados: mais de {MAX_TRAIL_BODIES} corpos.
        </Text>
      )}
    </Stack>
  );
}
