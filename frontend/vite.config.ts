import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// The API does not send CORS headers. Leave VITE_API_BASE_URL empty so the
// browser calls this dev server, which forwards /api to the Spring Boot app.
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
