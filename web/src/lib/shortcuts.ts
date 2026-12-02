import { type ToolId, TOOLS } from './slingshot.ts';

/** Ação disparada por uma tecla. */
export type ShortcutAction =
  | { type: 'tool'; toolId: ToolId }
  | { type: 'reframe' }
  | { type: 'remove' }
  | { type: 'cancel' }
  | { type: 'help' }
  | { type: 'follow' }
  | { type: 'panel'; side: 'left' | 'right' }
  | { type: 'zoom'; factor: number };

/** Teclas modificadoras pressionadas junto. */
export interface Modifiers {
  ctrlKey: boolean;
  metaKey: boolean;
  altKey: boolean;
}

/** Fator de zoom de cada passo (roda, botões, teclas + e −). */
export const ZOOM_STEP = 1.25;

const TOOL_BY_KEY = new Map((Object.keys(TOOLS) as ToolId[]).map((id) => [TOOLS[id].shortcut.toLowerCase(), id]));

/**
 * Ação da tecla `key` (`KeyboardEvent.key`).
 *
 * @returns `null` para teclas sem atalho e para combinações com Ctrl, Cmd ou Alt, que ficam para o
 *   navegador.
 */
export function shortcutFor(key: string, modifiers: Modifiers): ShortcutAction | null {
  if (modifiers.ctrlKey || modifiers.metaKey || modifiers.altKey) return null;
  const toolId = TOOL_BY_KEY.get(key.toLowerCase());
  if (toolId) return { type: 'tool', toolId };
  switch (key) {
    case 'f':
    case 'F':
      return { type: 'reframe' };
    case 'Delete':
      return { type: 'remove' };
    case 'Escape':
      return { type: 'cancel' };
    case '?':
      return { type: 'help' };
    case 'c':
    case 'C':
      return { type: 'follow' };
    case '+':
    case '=':
      return { type: 'zoom', factor: ZOOM_STEP };
    case '-':
      return { type: 'zoom', factor: 1 / ZOOM_STEP };
    case '[':
      return { type: 'panel', side: 'left' };
    case ']':
      return { type: 'panel', side: 'right' };
    default:
      return null;
  }
}

/** Linha da tabela de atalhos da ajuda. */
export interface ShortcutHelp {
  keys: string[];
  description: string;
}

/** Atalhos de teclado, na ordem da janela de ajuda. */
export const SHORTCUT_HELP: ShortcutHelp[] = [
  ...(Object.keys(TOOLS) as ToolId[]).map((id) => ({ keys: [TOOLS[id].shortcut], description: `Ferramenta ${TOOLS[id].label}` })),
  { keys: ['F'], description: 'Enquadrar todos os corpos' },
  { keys: ['+', '−'], description: 'Aproximar e afastar' },
  { keys: ['C'], description: 'Seguir o corpo selecionado com a câmera (de novo para parar)' },
  { keys: ['Ctrl K', '/'], description: 'Buscar um corpo pelo id' },
  { keys: ['[', ']'], description: 'Recolher ou abrir o painel esquerdo e o direito' },
  { keys: ['Delete'], description: 'Remover o corpo selecionado' },
  { keys: ['Esc'], description: 'Cancelar o gesto e fechar o cartão do corpo' },
  { keys: ['?'], description: 'Abrir esta ajuda' },
];
