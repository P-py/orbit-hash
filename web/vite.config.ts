import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

/** Gateway usado pelo servidor de desenvolvimento (`npm run dev`); o Compose publica o gateway-1 em 8080. */
const gateway = process.env.ORBITHASH_GATEWAY ?? 'localhost:8080';

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': { target: `http://${gateway}` },
      '/ws': { target: `ws://${gateway}`, ws: true },
    },
  },
  build: {
    outDir: 'dist',
    chunkSizeWarningLimit: 1500,
  },
  test: {
    include: ['src/**/*.test.ts'],
    environment: 'node',
    coverage: {
      provider: 'v8',
      include: ['src/lib/**/*.ts'],
      exclude: ['src/lib/**/*.test.ts'],
      reporter: ['text-summary', 'html'],
      thresholds: { lines: 75 },
    },
  },
});
