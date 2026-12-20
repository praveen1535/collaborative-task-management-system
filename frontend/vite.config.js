import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// The production build is written straight into Spring Boot's static folder,
// so one jar serves both the REST API and the React UI.
export default defineConfig({
  plugins: [react()],
  build: {
    outDir: '../src/main/resources/static',
    emptyOutDir: true,
  },
  server: {
    // Only for `npm run dev`: proxy API + WebSocket calls to Spring Boot on 8080.
    proxy: {
      '/api': 'http://localhost:8080',
      '/ws': { target: 'ws://localhost:8080', ws: true },
    },
  },
});
