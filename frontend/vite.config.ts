import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// The Spring app runs on :8080. Proxying /api through Vite keeps the browser on one origin,
// so the session and XSRF-TOKEN cookies just work: no CORS, and SameSite=Lax is fine.
const backend = process.env.BACKEND_URL ?? 'http://localhost:8080'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': backend,
      '/v3/api-docs': backend,
    },
  },
})
