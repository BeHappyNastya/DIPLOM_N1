import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const target = 'http://127.0.0.1:3001';
const proxy = {
  '/api': { target, changeOrigin: false },
  '/ws': { target, ws: true, changeOrigin: false },
};

export default defineConfig({
  plugins: [react()],
  server: { host: 'localhost', port: 3000, strictPort: true, proxy },
  preview: { host: 'localhost', port: 3000, strictPort: true, proxy },
});
