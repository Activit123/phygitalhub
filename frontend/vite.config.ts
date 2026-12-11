import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    // În dezvoltare, cererile /api merg la backend-ul local.
    proxy: { '/api': 'http://localhost:8080' },
  },
})
