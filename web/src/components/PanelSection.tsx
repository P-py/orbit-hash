import { ActionIcon, Collapse, Group, Title } from '@mantine/core';
import { IconChevronDown, IconChevronRight } from '@tabler/icons-react';
import type { ReactNode } from 'react';
import { type AsideSection, useUi } from '../state/ui.ts';

/** Seção recolhível do painel direito; aberta ou fechada, fica guardada nas preferências. */
export function PanelSection({ section, title, children }: { section: AsideSection; title: string; children: ReactNode }) {
  const open = useUi((state) => state.sections[section]);
  const toggle = useUi((state) => state.toggleSection);
  const Chevron = open ? IconChevronDown : IconChevronRight;

  return (
    <div>
      <Group gap={4} wrap="nowrap" style={{ cursor: 'pointer' }} onClick={() => toggle(section)}>
        <ActionIcon variant="subtle" color="gray" size="sm" aria-label={`${open ? 'Recolher' : 'Abrir'} ${title}`}>
          <Chevron size={14} />
        </ActionIcon>
        <Title order={6} c="dimmed" tt="uppercase">
          {title}
        </Title>
      </Group>
      <Collapse expanded={open}>
        <div style={{ paddingTop: 8 }}>{children}</div>
      </Collapse>
    </div>
  );
}
