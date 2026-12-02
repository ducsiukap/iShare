import { fileURLToPath, URL } from 'node:url'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// ARCH-001 §3.3, §6.12: dev server 5173, proxy "/api" sang backend 8080 để frontend và backend cùng origin
// (cookie refresh token SameSite=Strict chạy được, không cần CORS). Proxy truyền luồng SSE /api/v1/stream bình thường.
export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': { target: 'http://localhost:8080', changeOrigin: false },
    },
  },
})
