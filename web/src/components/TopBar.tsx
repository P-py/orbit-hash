import { Badge, Group, Text, TextInput } from '@mantine/core';
import { useState } from 'react';
import { RUN_STATE_LABELS } from '../lib/universe.ts';
import { sendHello } from '../services/session.ts';
import { useUi } from '../state/ui.ts';

const integer = new Intl.NumberFormat('pt-BR');
const decimal = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

function NicknameInput() {
  const nickname = useUi((state) => state.nickname);
  const setNickname = useUi((state) => state.setNickname);
  const [draft, setDraft] = useState(nickname);

  function commit() {
    const value = draft.trim();
    if (!value || value === nickname) return;
    setNickname(value);
    sendHello();
  }

  return (
    <TextInput
      aria-label="Apelido"
      leftSection={<Text size="xs" c="dimmed">Apelido</Text>}
      leftSectionWidth={64}
      size="xs"
      w={220}
      maxLength={24}
      value={draft}
      onChange={(event) => setDraft(event.currentTarget.value)}
      onBlur={commit}
      onKeyDown={(event) => event.key === 'Enter' && event.currentTarget.blur()}
    />
  );
}

/** Barra superior: conexão, situação do universo, tick, tempo simulado, corpos e apelido. */
export function TopBar() {
  const connection = useUi((state) => state.connection);
  const gatewayId = useUi((state) => state.gatewayId);
  const summary = useUi((state) => state.summary);
  const open = connection === 'aberta';
  const stateLabel = summary === null ? 'aguardando quadros' : summary.runState === null ? 'sem quadros recentes' : RUN_STATE_LABELS[summary.runState];

  return (
    <Group h="100%" px="md" gap="lg" wrap="nowrap">
      <Text fw={700} size="lg">
        OrbitHash
      </Text>
      <Badge variant="light" color={open ? 'green' : 'red'} leftSection="●">
        {open ? (gatewayId ?? 'conectado') : 'reconectando…'}
      </Badge>
      <Badge variant="default">{stateLabel}</Badge>
      <Text size="sm" c="dimmed">
        tick <Text span c="bright" ff="monospace">{summary ? integer.format(summary.tick) : '—'}</Text>
      </Text>
      <Text size="sm" c="dimmed">
        t = <Text span c="bright" ff="monospace">{summary ? decimal.format(summary.simTime) : '—'}</Text>
      </Text>
      <Text size="sm" c="dimmed">
        <Text span c="bright" ff="monospace">{summary ? integer.format(summary.bodyCount) : '—'}</Text> corpos
      </Text>
      <Group ml="auto">
        <NicknameInput />
      </Group>
    </Group>
  );
}
