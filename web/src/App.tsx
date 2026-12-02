import { AppShell, Divider, ScrollArea, Stack } from '@mantine/core';
import { useEffect } from 'react';
import { BodyCard } from './components/BodyCard.tsx';
import { BodySearch } from './components/BodySearch.tsx';
import { ClusterPanel } from './components/ClusterPanel.tsx';
import { CoordinatorNotice } from './components/CoordinatorNotice.tsx';
import { CameraControls } from './components/CameraControls.tsx';
import { HelpDialog } from './components/HelpDialog.tsx';
import { MetricsChart } from './components/MetricsChart.tsx';
import { PanelSection } from './components/PanelSection.tsx';
import { RingView } from './components/RingView.tsx';
import { Toolbar } from './components/Toolbar.tsx';
import { DisplayPanel } from './components/DisplayPanel.tsx';
import { EventsFeed } from './components/EventsFeed.tsx';
import { ToolPanel } from './components/ToolPanel.tsx';
import { TopBar } from './components/TopBar.tsx';
import { UniverseCanvas } from './components/UniverseCanvas.tsx';
import { UniversePanel } from './components/UniversePanel.tsx';
import { shortcutFor } from './lib/shortcuts.ts';
import { publishSummary, removeSelected, selectBody, startSession, toggleFollow } from './services/session.ts';
import { live, reframe, zoomCenter } from './state/live.ts';
import { useUi } from './state/ui.ts';

/** Intervalo entre os resumos do estado vivo para os painéis React (5 por segundo). */
const SUMMARY_INTERVAL_MS = 200;
/** Campos de texto em que as teclas de atalho não valem. */
const TEXT_FIELDS = 'input:not([type=radio]):not([type=checkbox]):not([type=range]), textarea, select';

function onKeyDown(event: KeyboardEvent) {
  if (event.target instanceof Element && event.target.matches(TEXT_FIELDS)) return;
  const action = shortcutFor(event.key, event);
  if (!action) return;
  const ui = useUi.getState();
  if (ui.helpOpen) return;
  switch (action.type) {
    case 'tool':
      live.gesture = null;
      ui.setTool(action.toolId);
      break;
    case 'reframe':
      reframe();
      break;
    case 'remove':
      removeSelected();
      break;
    case 'cancel':
      live.gesture = null;
      selectBody(null);
      break;
    case 'help':
      ui.setHelpOpen(true);
      break;
    case 'follow':
      toggleFollow();
      break;
    case 'zoom':
      zoomCenter(action.factor);
      break;
    case 'panel':
      if (action.side === 'left') ui.toggleNavbar();
      else ui.toggleAside();
      break;
  }
}

/** Raiz da interface: barra superior, painéis laterais e o canvas do universo. */
export function App() {
  const navbarOpen = useUi((state) => state.navbarOpen);
  const asideOpen = useUi((state) => state.asideOpen);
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
    <AppShell
      header={{ height: 52 }}
      navbar={{ width: 250, breakpoint: 0, collapsed: { desktop: !navbarOpen, mobile: !navbarOpen } }}
      aside={{ width: 360, breakpoint: 0, collapsed: { desktop: !asideOpen, mobile: !asideOpen } }}
    >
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
          <Toolbar />
          <CameraControls />
          <BodyCard />
          <CoordinatorNotice />
        </div>
        <HelpDialog />
        <BodySearch />
      </AppShell.Main>
      <AppShell.Aside p="md">
        <Stack gap="md" h="100%">
          <ScrollArea.Autosize mah="65%" type="auto" offsetScrollbars>
            <Stack gap="md">
              <PanelSection section="metrics" title="Métricas">
                <MetricsChart />
              </PanelSection>
              <PanelSection section="cluster" title="Cluster">
                <Stack gap="xs">
                  <RingView />
                  <ClusterPanel />
                </Stack>
              </PanelSection>
            </Stack>
          </ScrollArea.Autosize>
          <Divider />
          <div style={{ flex: 1, minHeight: 0 }}>
            <EventsFeed />
          </div>
        </Stack>
      </AppShell.Aside>
    </AppShell>
  );
}
