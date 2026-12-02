import { AppShell, Divider, ScrollArea, Stack } from '@mantine/core';
import { useEffect } from 'react';
import { BodyCard } from './components/BodyCard.tsx';
import { DisplayPanel } from './components/DisplayPanel.tsx';
import { EventsFeed } from './components/EventsFeed.tsx';
import { ToolPanel } from './components/ToolPanel.tsx';
import { TopBar } from './components/TopBar.tsx';
import { UniverseCanvas } from './components/UniverseCanvas.tsx';
import { UniversePanel } from './components/UniversePanel.tsx';
import { publishSummary, removeSelected, selectBody, startSession } from './services/session.ts';
import { live, reframe } from './state/live.ts';

/** Intervalo entre os resumos do estado vivo para os painéis React (5 por segundo). */
const SUMMARY_INTERVAL_MS = 200;
/** Campos de texto em que as teclas de atalho não valem. */
const TEXT_FIELDS = 'input:not([type=radio]):not([type=checkbox]):not([type=range]), textarea, select';

function onKeyDown(event: KeyboardEvent) {
  if (event.target instanceof Element && event.target.matches(TEXT_FIELDS)) return;
  if (event.key === 'f' || event.key === 'F') reframe();
  if (event.key === 'Delete') removeSelected();
  if (event.key === 'Escape') {
    live.gesture = null;
    selectBody(null);
  }
}

/** Raiz da interface: barra superior, painéis laterais e o canvas do universo. */
export function App() {
  useEffect(() => startSession(), []);

  useEffect(() => {
    const timer = setInterval(() => publishSummary(performance.now()), SUMMARY_INTERVAL_MS);
    window.addEventListener('keydown', onKeyDown);
    return () => {
      clearInterval(timer);
      window.removeEventListener('keydown', onKeyDown);
    };
  }, []);

  return (
    <AppShell header={{ height: 52 }} navbar={{ width: 250, breakpoint: 0 }} aside={{ width: 320, breakpoint: 0 }}>
      <AppShell.Header>
        <TopBar />
      </AppShell.Header>
      <AppShell.Navbar p="md">
        <ScrollArea type="auto">
          <Stack gap="md">
            <UniversePanel />
            <Divider />
            <ToolPanel />
            <Divider />
            <DisplayPanel />
          </Stack>
        </ScrollArea>
      </AppShell.Navbar>
      <AppShell.Main h="100dvh">
        <div style={{ position: 'relative', width: '100%', height: '100%' }}>
          <UniverseCanvas />
          <BodyCard />
        </div>
      </AppShell.Main>
      <AppShell.Aside p="md">
        <EventsFeed />
      </AppShell.Aside>
    </AppShell>
  );
}
