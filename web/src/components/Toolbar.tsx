import { ActionIcon, Kbd, Paper, Group, Tooltip, Text } from '@mantine/core';
import {
  IconCircleFilled,
  IconHandFinger,
  IconHelp,
  IconMeteor,
  IconPlanet,
  IconPointer,
  IconSearch,
  IconSun,
  type Icon,
} from '@tabler/icons-react';
import { spotlight } from '@mantine/spotlight';
import { type ToolId, TOOLS } from '../lib/slingshot.ts';
import { useUi } from '../state/ui.ts';

const ICONS: Record<ToolId, Icon> = {
  SELECT: IconPointer,
  PLANET: IconPlanet,
  STAR: IconSun,
  ASTEROID: IconMeteor,
  BLACK_HOLE: IconCircleFilled,
  PUSH: IconHandFinger,
};

function TipLabel({ label, shortcut }: { label: string; shortcut: string }) {
  return (
    <Group gap={6} wrap="nowrap">
      <Text size="xs">{label}</Text>
      <Kbd size="xs">{shortcut}</Kbd>
    </Group>
  );
}

/** Barra de ferramentas flutuante no topo do canvas, com dicas e atalhos; os últimos botões abrem a busca e a ajuda. */
export function Toolbar() {
  const toolId = useUi((state) => state.toolId);
  const setTool = useUi((state) => state.setTool);
  const setHelpOpen = useUi((state) => state.setHelpOpen);

  return (
    <Paper pos="absolute" top={12} left="50%" p={4} withBorder shadow="md" style={{ transform: 'translateX(-50%)', zIndex: 5 }}>
      <Group gap={4} wrap="nowrap">
        {(Object.keys(TOOLS) as ToolId[]).map((id) => {
          const ToolIcon = ICONS[id];
          return (
            <Tooltip key={id} label={<TipLabel label={TOOLS[id].label} shortcut={TOOLS[id].shortcut} />} withArrow>
              <ActionIcon
                size="lg"
                variant={toolId === id ? 'filled' : 'subtle'}
                color={toolId === id ? 'blue' : 'gray'}
                aria-label={TOOLS[id].label}
                aria-pressed={toolId === id}
                onClick={() => setTool(id)}
              >
                <ToolIcon size={20} stroke={1.6} />
              </ActionIcon>
            </Tooltip>
          );
        })}
        <Tooltip label={<TipLabel label="Buscar corpo" shortcut="Ctrl K" />} withArrow>
          <ActionIcon size="lg" variant="subtle" color="gray" aria-label="Buscar corpo" onClick={() => spotlight.open()}>
            <IconSearch size={20} stroke={1.6} />
          </ActionIcon>
        </Tooltip>
        <Tooltip label={<TipLabel label="Ajuda e atalhos" shortcut="?" />} withArrow>
          <ActionIcon size="lg" variant="subtle" color="gray" aria-label="Ajuda" onClick={() => setHelpOpen(true)}>
            <IconHelp size={20} stroke={1.6} />
          </ActionIcon>
        </Tooltip>
      </Group>
    </Paper>
  );
}
