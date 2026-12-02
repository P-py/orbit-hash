import { Radio, Slider, Stack, Text, Title } from '@mantine/core';
import { massFor, toolHelp, type ToolId, TOOLS } from '../lib/slingshot.ts';
import { useUi } from '../state/ui.ts';

/** Ferramentas, slider de massa (escala logarítmica, relativa à estrela principal) e ajuda. */
export function ToolPanel() {
  const toolId = useUi((state) => state.toolId);
  const slider = useUi((state) => state.slider);
  const setTool = useUi((state) => state.setTool);
  const setSlider = useUi((state) => state.setSlider);
  const range = TOOLS[toolId].massRange;
  const relative = range ? massFor(range, slider, 1) : null;

  return (
    <Stack gap="xs">
      <Title order={6} c="dimmed" tt="uppercase">
        Ferramentas
      </Title>
      <Radio.Group value={toolId} onChange={(value) => setTool(value as ToolId)}>
        <Stack gap={6}>
          {(Object.keys(TOOLS) as ToolId[]).map((id) => (
            <Radio key={id} value={id} label={TOOLS[id].label} />
          ))}
        </Stack>
      </Radio.Group>
      <Text size="sm" c="dimmed" mt="xs">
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
