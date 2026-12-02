import { Badge, Button, CloseButton, ColorSwatch, Group, Paper, SimpleGrid, Stack, Text } from '@mantine/core';
import { IconCurrentLocation, IconTrash } from '@tabler/icons-react';
import { removeSelected, selectBody, toggleFollow } from '../services/session.ts';
import { useUi } from '../state/ui.ts';

/** Cartão do corpo selecionado, sobre o canto do canvas: dados, órbita prevista e botões de seguir e remover. */
export function BodyCard() {
  const card = useUi((state) => state.card);
  const following = useUi((state) => state.followId !== null && state.followId === state.selectedId);
  if (!card) return null;

  return (
    <Paper pos="absolute" top={64} left={12} w={320} p="sm" withBorder shadow="md" style={{ zIndex: 10 }}>
      <Stack gap="xs">
        <Group gap="xs" wrap="nowrap">
          <ColorSwatch color={card.color} size={14} />
          <Text fw={700} truncate>
            {card.title}
          </Text>
          <Badge size="sm" variant="light" color="gray">
            {card.kind}
          </Badge>
          <CloseButton ml="auto" aria-label="Fechar" onClick={() => selectBody(null)} />
        </Group>
        <SimpleGrid cols={2} spacing="xs" verticalSpacing={2} style={{ gridTemplateColumns: 'auto 1fr' }}>
          {card.rows.map((row) => [
            <Text key={`${row.label}-l`} size="xs" c="dimmed">
              {row.label}
            </Text>,
            <Group key={`${row.label}-v`} gap={6} wrap="nowrap">
              {row.color && <ColorSwatch color={row.color} size={10} radius={2} />}
              <Text size="xs" ff="monospace">
                {row.text}
              </Text>
            </Group>,
          ])}
        </SimpleGrid>
        {card.notes.map((note) => (
          <Text key={note} size="xs" c="dimmed">
            {note}
          </Text>
        ))}
        <Group grow gap="xs">
          <Button
            size="xs"
            variant={following ? 'filled' : 'default'}
            leftSection={<IconCurrentLocation size={14} />}
            onClick={toggleFollow}
          >
            {following ? 'Seguindo' : 'Seguir'}
          </Button>
          <Button size="xs" color="red" variant="light" leftSection={<IconTrash size={14} />} onClick={removeSelected}>
            Remover
          </Button>
        </Group>
      </Stack>
    </Paper>
  );
}
