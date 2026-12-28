<template>
  <router-view />
</template>

<script setup>
import { onMounted } from 'vue'
import { useAuthStore } from '@/stores/auth'
import { useRouter } from 'vue-router'

const auth = useAuthStore()
const router = useRouter()

onMounted(async () => {
  // 刷新：用已存 token 恢复登录态
  if (auth.isLoggedIn && !auth.user) {
    const ok = await auth.restore()
    if (!ok) router.replace('/login')
  }
})
</script>

<style>
:root {
  --jianai-primary: #2b6cb0;
}
* { box-sizing: border-box; }
html, body, #app { height: 100%; margin: 0; padding: 0; }
body {
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif;
  background: #f5f7fa;
  color: #1f2d3d;
}
a { text-decoration: none; }
</style>
