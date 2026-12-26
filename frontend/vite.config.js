import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// 本地开发把接口和示例页代理到 Spring Boot，避免浏览器跨域。
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': 'http://localhost:8080',
      '/sample': 'http://localhost:8080',
    },
  },
})
