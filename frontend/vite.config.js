import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    // host: true expone el dev server en la red local, para poder abrirlo
    // desde el teléfono con la IP del equipo.
    host: true,
    port: 5173,
  },
  build: {
    // El backend sirve esta carpeta como raíz web.
    outDir: 'dist',
  },
})
