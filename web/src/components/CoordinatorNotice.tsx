import { Group, Paper, Text } from '@mantine/core';
import { IconPlugConnectedX } from '@tabler/icons-react';
import { useUi } from '../state/ui.ts';

/**
 * Aviso sobre o canvas enquanto o coordenador não publica quadros. O último quadro continua visível e o
 * aviso não bloqueia o mouse: os comandos continuam sendo enviados e esperam na fila.
 */
export function CoordinatorNotice() {
  const available = useUi((state) => state.coordinatorAvailable);
  if (available) return null;
  return (
    <div
      role="alert"
      style={{
        position: 'absolute',
        inset: 0,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        background: 'rgba(8, 10, 20, 0.55)',
        pointerEvents: 'none',
        zIndex: 5,
      }}
    >
      <Paper withBorder shadow="md" px="lg" py="md" radius="md">
        <Group gap="sm" wrap="nowrap">
          <IconPlugConnectedX size={22} color="var(--mantine-color-orange-5)" />
          <Text fw={600}>Coordenador indisponível — comandos ficam na fila</Text>
        </Group>
      </Paper>
    </div>
  );
}
