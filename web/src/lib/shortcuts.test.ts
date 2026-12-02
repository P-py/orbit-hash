import { describe, expect, it } from 'vitest';
import { SHORTCUT_HELP, shortcutFor, ZOOM_STEP } from './shortcuts.ts';

const none = { ctrlKey: false, metaKey: false, altKey: false };

describe('atalhos', () => {
  it('deve escolher a ferramenta pela letra, maiúscula ou minúscula', () => {
    expect(shortcutFor('p', none)).toEqual({ type: 'tool', toolId: 'PLANET' });
    expect(shortcutFor('B', none)).toEqual({ type: 'tool', toolId: 'BLACK_HOLE' });
    expect(shortcutFor('v', none)).toEqual({ type: 'tool', toolId: 'SELECT' });
  });

  it('deve mapear as teclas de câmera, remoção, cancelamento e ajuda', () => {
    expect(shortcutFor('f', none)).toEqual({ type: 'reframe' });
    expect(shortcutFor('Delete', none)).toEqual({ type: 'remove' });
    expect(shortcutFor('Escape', none)).toEqual({ type: 'cancel' });
    expect(shortcutFor('?', none)).toEqual({ type: 'help' });
    expect(shortcutFor('c', none)).toEqual({ type: 'follow' });
    expect(shortcutFor('+', none)).toEqual({ type: 'zoom', factor: ZOOM_STEP });
    expect(shortcutFor('=', none)).toEqual({ type: 'zoom', factor: ZOOM_STEP });
    expect(shortcutFor('-', none)).toEqual({ type: 'zoom', factor: 1 / ZOOM_STEP });
    expect(shortcutFor('[', none)).toEqual({ type: 'panel', side: 'left' });
    expect(shortcutFor(']', none)).toEqual({ type: 'panel', side: 'right' });
  });

  it('deve deixar para o navegador as combinações com modificadores e as teclas sem atalho', () => {
    expect(shortcutFor('p', { ...none, ctrlKey: true })).toBeNull();
    expect(shortcutFor('e', { ...none, metaKey: true })).toBeNull();
    expect(shortcutFor('x', none)).toBeNull();
  });

  it('deve listar na ajuda uma linha por ferramenta e cada tecla uma única vez', () => {
    const keys = SHORTCUT_HELP.flatMap((help) => help.keys);

    expect(new Set(keys).size).toBe(keys.length);
    expect(SHORTCUT_HELP[0]).toEqual({ keys: ['V'], description: 'Ferramenta Selecionar' });
  });
});
