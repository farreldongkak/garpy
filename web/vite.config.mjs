import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = path.dirname(fileURLToPath(import.meta.url));

export default defineConfig({
  root,
  plugins: [react()],
  base: '/',
  css: { postcss: path.resolve(root, 'postcss.config.js') },
  build: {
    outDir: path.resolve(root, '../public'),
    emptyOutDir: false,
    target: 'es2019',
    assetsDir: 'assets',
  },
  server: {
    port: 5173,
    proxy: { '/api': 'http://127.0.0.1:3000' },
  },
});
