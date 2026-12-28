<template>
  <el-container class="layout">
    <el-aside width="220px" class="aside">
      <div class="brand">
        <span class="logo">✂️</span>
        <span>剪爱 Jian.Ai</span>
      </div>
      <el-menu :default-active="active" class="menu" @select="go" :collapse="false">
        <el-menu-item v-if="canOpen('/admin/dashboard')" index="/admin/dashboard"><el-icon><DataLine /></el-icon><span>经营看板</span></el-menu-item>
        <el-menu-item v-if="auth.role === 'ADMIN'" index="/admin/users"><el-icon><User /></el-icon><span>账号管理</span></el-menu-item>
        <el-menu-item v-if="auth.role === 'ADMIN'" index="/admin/demo-inbox">演示短信收件箱</el-menu-item>
        <el-menu-item v-if="canOpen('/admin/closures')" index="/admin/closures">临时停业与请假</el-menu-item>
        <el-menu-item v-if="canOpen('/admin/shifts')" index="/admin/shifts">交班对账</el-menu-item>
        <el-menu-item index="/admin/appointments"><el-icon><Calendar /></el-icon><span>预约管理</span></el-menu-item>
        <el-menu-item index="/admin/queue"><el-icon><Bell /></el-icon><span>排队叫号</span></el-menu-item>
        <el-menu-item index="/admin/service-records"><el-icon><Calendar /></el-icon><span>服务记录</span></el-menu-item>
        <el-menu-item v-if="canOpen('/admin/barbers')" index="/admin/barbers"><el-icon><User /></el-icon><span>技师管理</span></el-menu-item>
        <el-menu-item v-if="canOpen('/admin/members')" index="/admin/members"><el-icon><Medal /></el-icon><span>会员管理</span></el-menu-item>
        <el-menu-item v-if="canOpen('/admin/reviews')" index="/admin/reviews"><el-icon><Star /></el-icon><span>技师评价</span></el-menu-item>
        <el-menu-item v-if="canOpen('/admin/reports')" index="/admin/reports"><el-icon><Histogram /></el-icon><span>经营报表</span></el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div class="title">剪爱门店运营后台</div>
        <div class="user">
          <el-tag effect="dark" :type="roleTag">{{ roleLabel }}</el-tag>
          <span class="uname">{{ auth.user?.username }}</span>
          <el-button text :icon="SwitchButton" @click="logout">退出</el-button>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { DataLine, Calendar, Bell, User, Medal, Histogram, Star, SwitchButton } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const active = computed(() => route.path)
const roleLabel = computed(() => auth.roleLabel)
const roleTag = computed(() => {
  const m = { ADMIN: 'danger', MANAGER: 'warning', BARBER: 'success' }
  return m[auth.user?.role] || 'info'
})

function canOpen(path) { return auth.hasPerm(router.resolve(path).meta.permission) }
function go(path) { router.push(path) }
function logout() { auth.logout(); router.replace('/login') }
</script>

<style scoped>
.layout { height: 100vh; }
.aside { background: #1a365d; color: #fff; }
.brand { display: flex; align-items: center; gap: 8px; padding: 18px 16px; font-weight: 700; font-size: 17px; color: #fff; border-bottom: 1px solid rgba(255,255,255,.1); }
.logo { font-size: 20px; }
.menu { background: transparent; border-right: none; }
.menu :deep(.el-menu-item) { color: #cbd5e1; }
.menu :deep(.el-menu-item.is-active) { background: #2b6cb0; color: #fff; }
.menu :deep(.el-menu-item:hover) { background: rgba(255,255,255,.08); color: #fff; }
.header { display: flex; align-items: center; justify-content: space-between; background: #fff; border-bottom: 1px solid #ebeef5; }
.title { font-size: 16px; font-weight: 600; color: #1a365d; }
.user { display: flex; align-items: center; gap: 10px; }
.uname { font-size: 14px; color: #606266; }
.main { background: #f5f7fa; padding: 20px; }
</style>
