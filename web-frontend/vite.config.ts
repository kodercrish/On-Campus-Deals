import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

export default defineConfig({
  plugins: [react()],
  // Listen on IPv4 explicitly: by default Node picks IPv6 ([::1]) for "localhost", and the gateway
  // (Java) connects over IPv4, so it would find nothing on port 5173.
  preview: { host: '127.0.0.1', port: 5173 },
  server: {
    host: '127.0.0.1',
    port: 5173,
    // In development the page and the API share one address, like they do behind the gateway.
    proxy: {
      '/api': 'http://localhost:8080',
      '/ws': { target: 'ws://localhost:8080', ws: true },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: './src/test/setup.ts',
    css: false,
  },
});
