import { ActionIcon, Badge, Group, Text, TextInput, Tooltip } from '@mantine/core';
import {
  IconLayoutSidebarLeftCollapse,
  IconLayoutSidebarLeftExpand,
  IconLayoutSidebarRightCollapse,
  IconLayoutSidebarRightExpand,
  IconUsers,
} from '@tabler/icons-react';
import { useEffect, useState } from 'react';
import type { GatewayInfo } from '../contract/messages.ts';
import { getJson } from '../lib/api.ts';
import { unitsFor } from '../lib/body-info.ts';
import { formatRate, formatSimTime } from '../lib/format.ts';
import { RUN_STATE_LABELS } from '../lib/universe.ts';
import { sendHello } from '../services/session.ts';
import { useUi } from '../state/ui.ts';

const integer = new Intl.NumberFormat('pt-BR');
/** Intervalo da consulta de pessoas conectadas ao gateway. */
const SESSIONS_POLL_MS = 5000;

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

function useConnectedSessions(): number | null {
  const [sessions, setSessions] = useState<number | null>(null);
  useEffect(() => {
    const poll = () =>
      getJson<GatewayInfo>('/api/gateway')
        .then((info) => setSessions(info.connectedSessions))
        .catch(() => setSessions(null));
    poll();
    const timer = setInterval(poll, SESSIONS_POLL_MS);
    return () => clearInterval(timer);
  }, []);
  return sessions;
}

function PanelToggle({ side }: { side: 'left' | 'right' }) {
  const open = useUi((state) => (side === 'left' ? state.navbarOpen : state.asideOpen));
  const toggle = useUi((state) => (side === 'left' ? state.toggleNavbar : state.toggleAside));
  const icons = side === 'left'
    ? [IconLayoutSidebarLeftCollapse, IconLayoutSidebarLeftExpand]
    : [IconLayoutSidebarRightCollapse, IconLayoutSidebarRightExpand];
  const ToggleIcon = open ? icons[0] : icons[1];
  const label = `${open ? 'Recolher' : 'Abrir'} o painel ${side === 'left' ? 'esquerdo' : 'direito'} (${side === 'left' ? '[' : ']'})`;
  return (
    <Tooltip label={label} withArrow>
      <ActionIcon variant="subtle" color="gray" aria-label={label} onClick={toggle}>
        <ToggleIcon size={20} stroke={1.6} />
      </ActionIcon>
    </Tooltip>
  );
}

/**
 * Barra superior: painéis, conexão, situação do universo, tick, tempo simulado e ritmo, corpos, último
 * checkpoint, pessoas conectadas ao gateway e apelido.
 */
export function TopBar() {
  const connection = useUi((state) => state.connection);
  const gatewayId = useUi((state) => state.gatewayId);
  const summary = useUi((state) => state.summary);
  const lastCheckpointTick = useUi((state) => state.lastCheckpointTick);
  const units = unitsFor(useUi((state) => state.scenarioId));
  const sessions = useConnectedSessions();
  const open = connection === 'aberta';
  const coordinatorAvailable = useUi((state) => state.coordinatorAvailable);
  const stateLabel = !coordinatorAvailable
    ? 'coordenador indisponível'
    : summary === null
      ? 'aguardando quadros'
      : summary.runState === null
        ? 'sem quadros recentes'
        : RUN_STATE_LABELS[summary.runState];

  return (
    <Group h="100%" px="md" gap="lg" wrap="nowrap">
      <PanelToggle side="left" />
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
        t = <Text span c="bright" ff="monospace">{summary ? formatSimTime(summary.simTime, units) : '—'}</Text>
      </Text>
      <Tooltip label="Tempo simulado por segundo de relógio" withArrow>
        <Text size="sm" c="dimmed">
          ritmo <Text span c="bright" ff="monospace">{summary && summary.rate !== null ? formatRate(summary.rate, units) : '—'}</Text>
        </Text>
      </Tooltip>
      <Text size="sm" c="dimmed">
        <Text span c="bright" ff="monospace">{summary ? integer.format(summary.bodyCount) : '—'}</Text> corpos
      </Text>
      <Tooltip label="Último checkpoint gravado: após uma queda, o universo volta deste tick" withArrow>
        <Text size="sm" c="dimmed">
          💾 tick <Text span c="bright" ff="monospace">{lastCheckpointTick === null ? '—' : integer.format(lastCheckpointTick)}</Text>
        </Text>
      </Tooltip>
      <Group ml="auto" gap="md" wrap="nowrap">
        <Tooltip label="Pessoas conectadas a este gateway" withArrow>
          <Badge variant="default" leftSection={<IconUsers size={12} />}>
            {sessions ?? '—'}
          </Badge>
        </Tooltip>
        <NicknameInput />
        <PanelToggle side="right" />
      </Group>
    </Group>
  );
}
