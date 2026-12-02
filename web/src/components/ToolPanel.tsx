import { Slider, Stack, Text, Title } from '@mantine/core';
import { massFor, toolHelp, TOOLS } from '../lib/slingshot.ts';
import { useUi } from '../state/ui.ts';

/** Ferramenta atual: nome, slider de massa (escala logarítmica, relativa à estrela principal) e ajuda. */
export function ToolPanel() {
  const toolId = useUi((state) => state.toolId);
  const slider = useUi((state) => state.slider);
  const setSlider = useUi((state) => state.setSlider);
  const range = TOOLS[toolId].massRange;
  const relative = range ? massFor(range, slider, 1) : null;

  return (
    <Stack gap="xs">
      <Title order={6} c="dimmed" tt="uppercase">
        Ferramenta
      </Title>
      <Text fw={600}>{TOOLS[toolId].label}</Text>
      <Text size="sm" c="dimmed">
        Massa
      </Text>
      <Slider
        aria-label="Massa"
        min={0}
        max={1}
        step={0.001}
        value={slider}
        onChange={setSlider}
        disabled={relative === null}
        label={null}
      />
      <Text size="sm" ff="monospace">
        {relative === null ? '—' : `${relative.toExponential(1).replace('.', ',')} × estrela principal`}
      </Text>
      <Text size="xs" c="dimmed">
        {toolHelp(toolId)}
      </Text>
    </Stack>
  );
}
