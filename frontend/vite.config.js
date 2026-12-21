import { fileURLToPath, URL } from 'node:url'

import vue from '@vitejs/plugin-vue'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [
    vue(),
    Components({
      dts: false,
      resolvers: [ElementPlusResolver()],
    }),
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/uploads': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
  build: {
    // 构建产物直接放进 Spring Boot 的静态资源目录：
    // 生产环境只需要部署一个后端服务，前端由 Spring Boot 同源提供。
    outDir: '../backend/src/main/resources/static',
    emptyOutDir: true,
  },
  test: {
    // 当前测试覆盖纯函数和 Pinia store，不需要浏览器 DOM。
    environment: 'node',
    include: ['src/**/*.test.js'],
  },
})
