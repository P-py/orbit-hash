import { Group, ScrollArea, SegmentedControl, Stack, Switch, Text, Title } from '@mantine/core';
import { type EventFilter, matchesFilter } from '../lib/events.ts';
import { useUi } from '../state/ui.ts';

const clock = new Intl.DateTimeFormat('pt-BR', { hour: '2-digit', minute: '2-digit', second: '2-digit' });
const FILTERS: { value: EventFilter; label: string }[] = [
  { value: 'all', label: 'Todos' },
  { value: 'commands', label: 'Comandos' },
  { value: 'cluster', label: 'Cluster' },
  { value: 'universe', label: 'Universo' },
];

/** Feed de eventos: os 50 mais recentes, o último no topo, com filtro por categoria e "só os meus". */
export function EventsFeed() {
  const events = useUi((state) => state.events);
  const filter = useUi((state) => state.feedFilter);
  const mineOnly = useUi((state) => state.mineOnly);
  const nickname = useUi((state) => state.nickname);
  const setFeedFilter = useUi((state) => state.setFeedFilter);
  const visible = events.filter((item) => matchesFilter(item.event, filter, mineOnly, nickname));

  return (
    <Stack gap="xs" h="100%">
      <Title order={6} c="dimmed" tt="uppercase">
        Eventos
      </Title>
      <SegmentedControl size="xs" fullWidth data={FILTERS} value={filter} onChange={(value) => setFeedFilter(value as EventFilter, mineOnly)} />
      <Switch size="xs" label="Só os meus comandos" checked={mineOnly} onChange={(event) => setFeedFilter(filter, event.currentTarget.checked)} />
      <ScrollArea flex={1} type="auto">
        <Stack gap={6}>
          {visible.length === 0 && (
            <Text size="xs" c="dimmed">
              Nenhum evento por enquanto.
            </Text>
          )}
          {visible.map(({ id, receivedAt, line }) => (
            <Group key={id} gap="xs" wrap="nowrap" align="flex-start">
              <Text size="xs" c="dimmed" ff="monospace">
                {clock.format(receivedAt)}
              </Text>
              <Text size="xs" c={line.muted ? 'dimmed' : undefined}>
                {line.icon} {line.text}
              </Text>
            </Group>
          ))}
        </Stack>
      </ScrollArea>
    </Stack>
  );
}
