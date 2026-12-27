import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// En développement, Vite redirige /api vers WildFly :
//   http://localhost:5173/api/health  ->  http://localhost:8080/fretoptim/api/health
// Le navigateur ne parle qu'à une seule origine : pas de problème CORS.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => '/fretoptim' + path,
      },
    },
  },
})
