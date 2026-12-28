import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 前端开发服务器：默认 5173（与后端 SecurityConfig CORS 白名单一致）
// API 直接指向后端 http://localhost:8080（CORS 已放行 5173）
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    host: true,
    // 同源代理：手机/同网设备访问 http://<电脑IP>:5173 时，
    // /api 请求由 dev server 转发到本机后端 :8080，规避 localhost 与 CORS 问题
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        configure: (proxy) => {
          // 删除浏览器带来的 Origin（手机为 http://<IP>:5173，不在后端 CORS 白名单），
          // 让后端按 server-to-server 处理（同 curl 不带 Origin 时放行），避免 403。
          // 本机 localhost:5173 访问同样受益，且不影响直连 8080 的联调脚本。
          proxy.on('proxyReq', (proxyReq) => {
            proxyReq.removeHeader('origin')
          })
        }
      }
    }
  },
  build: {
    outDir: 'dist',
    chunkSizeWarningLimit: 1500
  }
})
