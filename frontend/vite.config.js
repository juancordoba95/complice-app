import tailwindcss from '@tailwindcss/vite'
import basicSsl from '@vitejs/plugin-basic-ssl'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  // basicSsl: HTTPS con certificado autofirmado, necesario para usar la geolocalización desde el celular
  plugins: [react(), tailwindcss(), basicSsl()],
  server: {
    // Expone el dev server en la red local para probar desde el celular
    host: true,
    proxy: {
      // /api/users/login -> http://localhost:8080/users/login
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, ''),
      },
    },
  },
})
