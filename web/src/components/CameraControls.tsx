import { ActionIcon, Group, Kbd, Paper, Text, Tooltip } from '@mantine/core';
import { IconCurrentLocation, IconFocusCentered, IconZoomIn, IconZoomOut, type Icon } from '@tabler/icons-react';
import { ZOOM_STEP } from '../lib/shortcuts.ts';
import { toggleFollow } from '../services/session.ts';
import { reframe, zoomCenter } from '../state/live.ts';
import { useUi } from '../state/ui.ts';

function Control({ icon: ControlIcon, label, shortcut, active, onClick }: { icon: Icon; label: string; shortcut: string; active?: boolean; onClick: () => void }) {
  return (
    <Tooltip
      label={
        <Group gap={6} wrap="nowrap">
          <Text size="xs">{label}</Text>
          <Kbd size="xs">{shortcut}</Kbd>
        </Group>
      }
      withArrow
    >
      <ActionIcon size="lg" variant={active ? 'filled' : 'subtle'} color={active ? 'blue' : 'gray'} aria-label={label} aria-pressed={active} onClick={onClick}>
        <ControlIcon size={20} stroke={1.6} />
      </ActionIcon>
    </Tooltip>
  );
}

/** Controles de câmera no canto inferior esquerdo do canvas: zoom, enquadrar e seguir o selecionado. */
export function CameraControls() {
  const following = useUi((state) => state.followId !== null);

  return (
    <Paper pos="absolute" left={12} bottom={12} p={4} withBorder shadow="md" style={{ zIndex: 5 }}>
      <Group gap={4} wrap="nowrap">
        <Control icon={IconZoomIn} label="Aproximar" shortcut="+" onClick={() => zoomCenter(ZOOM_STEP)} />
        <Control icon={IconZoomOut} label="Afastar" shortcut="−" onClick={() => zoomCenter(1 / ZOOM_STEP)} />
        <Control icon={IconFocusCentered} label="Enquadrar todos" shortcut="F" onClick={reframe} />
        <Control icon={IconCurrentLocation} label="Seguir o selecionado" shortcut="C" active={following} onClick={toggleFollow} />
      </Group>
    </Paper>
  );
}
