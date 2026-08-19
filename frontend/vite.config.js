import { defineConfig, loadEnv } from 'vite';
import vue from '@vitejs/plugin-vue';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');

  return {
    plugins: [vue()],
    server: {
      port: 5173,
      proxy: {
        '/petjari': {
          target: env.PETJARI_BACKEND_TARGET || 'http://localhost:8080',
          changeOrigin: true,
          ws: true,
        },
        '/ai': {
          target: env.PETJARI_AI_TARGET || 'http://localhost:8001',
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/ai/, ''),
        },
      },
    },
  };
});
