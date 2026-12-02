import { createTheme } from '@mantine/core';

/** Tema escuro da interface: fundo azul-noite (`docs/05`, paleta) e fonte do sistema. */
export const theme = createTheme({
  primaryColor: 'blue',
  fontFamily: 'system-ui, -apple-system, "Segoe UI", Roboto, sans-serif',
  defaultRadius: 'md',
});
