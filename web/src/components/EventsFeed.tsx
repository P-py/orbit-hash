import { Group, ScrollArea, Stack, Text, Title } from '@mantine/core';
import { useUi } from '../state/ui.ts';

const clock = new Intl.DateTimeFormat('pt-BR', { hour: '2-digit', minute: '2-digit', second: '2-digit' });

/** Feed de eventos: os 50 mais recentes, o último no topo. */
export function EventsFeed() {
  const events = useUi((state) => state.events);

  return (
    <Stack gap="xs" h="100%">
      <Title order={6} c="dimmed" tt="uppercase">
        Eventos
      </Title>
      <ScrollArea flex={1} type="auto">
        <Stack gap={6}>
          {events.map(({ id, receivedAt, line }) => (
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
