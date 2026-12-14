import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import tailwindcss from '@tailwindcss/vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// 스토리·테스트 화면에는 DevTools 버튼이 끼어들지 않게 한다.
const isStorybookOrTest = !!process.env.STORYBOOK || !!process.env.VITEST

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue(), tailwindcss(), !isStorybookOrTest && vueDevTools()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    headers: {
      'Referrer-Policy': 'no-referrer',
    },
    // /api 요청은 로컬 백엔드(Spring Boot)로 넘겨요 → CORS 신경 안 써도 됨
    proxy: {
      '/api': { target: 'http://localhost:8080', ws: true },
      '/mibt/images': 'http://localhost:8080',
      '/oauth2': 'http://localhost:8080',
      '/login/oauth2': 'http://localhost:8080',
    },
  },
})
