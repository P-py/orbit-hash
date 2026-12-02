import { Spotlight, type SpotlightActionData } from '@mantine/spotlight';
import { IconSearch } from '@tabler/icons-react';
import { useState } from 'react';
import { unitsFor } from '../lib/body-info.ts';
import { formatNumber } from '../lib/format.ts';
import { KIND_LABELS, kindName } from '../lib/palette.ts';
import { searchBodies } from '../lib/search.ts';
import { focusBody } from '../services/session.ts';
import { live } from '../state/live.ts';
import { useUi } from '../state/ui.ts';

/** Itens mostrados na busca; com 10 mil corpos, listar todos travaria a janela. */
const MAX_RESULTS = 30;

/**
 * Busca de corpo pelo id (Ctrl+K ou /): seleciona o corpo escolhido e centraliza a câmera nele.
 *
 * A lista é montada a partir do quadro atual quando a janela abre e a cada letra digitada.
 */
export function BodySearch() {
  const [query, setQuery] = useState('');
  const [actions, setActions] = useState<SpotlightActionData[]>([]);

  function refresh(text: string) {
    const current = live.buffer.current;
    if (!current) {
      setActions([]);
      return;
    }
    const { frame } = current;
    const units = unitsFor(useUi.getState().scenarioId);
    setActions(
      searchBodies(frame, text, MAX_RESULTS).map((i) => ({
        id: frame.ids[i],
        label: frame.ids[i],
        description: `${KIND_LABELS[kindName(frame.kinds[i])]} · ${formatNumber(frame.m[i])}${units.mass}`,
        onClick: () => focusBody(frame.ids[i]),
      })),
    );
  }

  return (
    <Spotlight
      actions={actions}
      query={query}
      onQueryChange={(text) => {
        setQuery(text);
        refresh(text);
      }}
      onSpotlightOpen={() => refresh(query)}
      filter={(_, all) => all}
      shortcut={['mod + K', '/']}
      nothingFound="Nenhum corpo com esse id"
      searchProps={{ leftSection: <IconSearch size={18} stroke={1.6} />, placeholder: 'Buscar corpo pelo id (ex.: earth, u-12)…' }}
      scrollable
      maxHeight={400}
    />
  );
}
