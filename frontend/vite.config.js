import { defineConfig } from 'vite'
import tailwindcss from '@tailwindcss/vite'

// Follow the backend's PORT setting so dev and the unified JAR agree.
const apiTarget = `http://localhost:${process.env.PORT || '8080'}`

export default defineConfig({
  plugins: [
    tailwindcss(),
  ],
  // MR-20: the relative /api/v1 base needs a proxy when running the Vite dev server.
  server: {
    proxy: {
      '/api': {
        target: apiTarget,
        changeOrigin: true,
      },
    },
  },
})