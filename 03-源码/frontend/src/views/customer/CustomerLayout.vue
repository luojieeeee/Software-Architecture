<template>
  <el-container class="layout">
    <el-header class="header">
      <div class="brand" @click="go('/customer/home')">
        <span class="logo">✂️</span>
        <span>剪爱 Jian.Ai</span>
      </div>
      <el-menu mode="horizontal" :default-active="active" class="nav" :ellipsis="false" @select="go">
        <el-menu-item index="/customer/home">门店与技师</el-menu-item>
        <el-menu-item index="/customer/book">预约理发</el-menu-item>
        <el-menu-item index="/customer/my">我的预约</el-menu-item>
        <el-menu-item index="/customer/queue">排队叫号</el-menu-item>
        <el-menu-item index="/customer/member">我的会员</el-menu-item>
      </el-menu>
      <div class="user">
        <el-badge :value="unread" :hidden="!unread" :max="99">
          <el-button link @click="go('/customer/notices')">消息</el-button>
        </el-badge>
        <el-tag effect="dark" type="success">{{ roleLabel }}</el-tag>
        <span class="uname">{{ auth.user?.username }}</span>
        <el-button text :icon="SwitchButton" @click="logout">退出</el-button>
      </div>
    </el-header>
    <el-main class="main">
      <el-alert v-if="ticket?.status === 2 && !onQueuePage" class="call-alert"
        :title="'轮到您了 · 票号 ' + ticket.ticketNo" type="warning" :closable="false" show-icon>
        <el-button text type="warning" @click="go('/customer/queue')">查看排队</el-button>
      </el-alert>
      <router-view />
    </el-main>

    <!-- 移动端底部标签栏：手机上替代顶部横向菜单，保证可导航 -->
    <nav class="tabbar">
      <router-link to="/customer/home" class="tab">
        <span class="ico">🏠</span><span>门店</span>
      </router-link>
      <router-link to="/customer/book" class="tab">
        <span class="ico">✂️</span><span>预约</span>
      </router-link>
      <router-link to="/customer/queue" class="tab">
        <span class="ico">🔔</span><span>排队</span>
      </router-link>
      <router-link to="/customer/member" class="tab">
        <span class="ico">💳</span><span>会员</span>
      </router-link>
      <router-link to="/customer/my" class="tab">
        <span class="ico">👤</span><span>我的</span>
      </router-link>
    </nav>
  </el-container>
</template>

<script setup>
import { computed, provide, ref } from 'vue'
import { ElNotification } from 'element-plus'
import { getMyTicket } from '@/api/queue'
import { unreadNotices } from '@/api/operations'
import { usePolling } from '@/composables/usePolling'
import { useRoute, useRouter } from 'vue-router'
import { SwitchButton } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const active = computed(() => route.path)
const roleLabel = computed(() => auth.roleLabel)
const onQueuePage = computed(() => route.path === '/customer/queue')
const ticket = ref(null)
const unread = ref(0)
usePolling(async () => { unread.value = await unreadNotices() }, 5000)
let lastCall = ''
let request = 0
let notification

async function refreshTicket(silent = false) {
  const current = ++request
  const next = await getMyTicket(silent)
  if (current !== request || !auth.isCustomer) return
  ticket.value = next
  if (next?.status !== 2) {
    notification?.close()
    return
  }

  const signature = next.id + '/' + next.calledAt
  if (signature === lastCall) return
  lastCall = signature
  notification?.close()
  notification = ElNotification({
    title: '轮到您了',
    message: '票号 ' + next.ticketNo + '，请前往技师处准备服务',
    type: 'warning',
    duration: 0,
    onClick: () => go('/customer/queue')
  })
}

provide('customerQueue', { ticket, refreshTicket })
usePolling(() => auth.user?.memberId && refreshTicket(true))

function go(path) {
  router.push(path)
}
function logout() {
  auth.logout()
  router.replace('/login')
}
</script>

<style scoped>
.layout { height: 100vh; }
.header {
  display: flex;
  align-items: center;
  gap: 16px;
  background: #fff;
  border-bottom: 1px solid #ebeef5;
  padding: 0 20px;
}
.brand { display: flex; align-items: center; gap: 8px; font-weight: 700; color: #1a365d; cursor: pointer; font-size: 18px; }
.logo { font-size: 22px; }
.nav { flex: 1; border-bottom: none; }
.user { display: flex; align-items: center; gap: 10px; }
.uname { font-size: 14px; color: #606266; }
.main { background: #f5f7fa; padding: 20px; }

.call-alert { margin-bottom: 12px; }
.tabbar { display: none; }

/* ===== 移动端（≤768px）：底部标签栏 + 不溢出 ===== */
@media (max-width: 768px) {
  .header { flex-wrap: nowrap; padding: 0 12px; gap: 8px; }
  .brand { font-size: 15px; }
  .nav { display: none; }
  .user { margin-left: auto; gap: 6px; }
  .user .el-tag { display: none; }
  .uname { display: none; }
  .main { padding: 12px; padding-bottom: 72px; }
  .tabbar {
    display: flex;
    position: fixed;
    left: 0; right: 0; bottom: 0;
    height: 56px;
    background: #fff;
    border-top: 1px solid #ebeef5;
    box-shadow: 0 -2px 8px rgba(0, 0, 0, .06);
    z-index: 1000;
  }
  .tab {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 2px;
    color: #909399;
    text-decoration: none;
    font-size: 11px;
  }
  .tab .ico { font-size: 20px; line-height: 1; }
  .tab.router-link-exact-active { color: #1a365d; font-weight: 600; }
}
</style>
