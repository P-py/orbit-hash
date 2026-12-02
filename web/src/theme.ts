import { createTheme, type MantineColorsTuple } from '@mantine/core';

/** Tons azul-noite no lugar do cinza escuro padrão, combinando com o fundo do canvas (`#0B1020`). */
const night: MantineColorsTuple = [
  '#C9D1DC',
  '#AEB8C6',
  '#8B98A9',
  '#5C6B82',
  '#2B355A',
  '#222B45',
  '#1C2440',
  '#131A30',
  '#0E1428',
  '#0B1020',
];

/** Tema escuro da interface. */
export const theme = createTheme({
  primaryColor: 'blue',
  fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, sans-serif',
  defaultRadius: 'md',
  colors: { dark: night },
});
