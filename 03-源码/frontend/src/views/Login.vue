<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { User, Lock } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { getDemoServer, isCustomerApk, saveDemoServer } from '@/api/demoServer'

const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const formRef = ref()

const form = reactive({ username: '', password: '', server: isCustomerApk ? getDemoServer() : '' })
const rules = {
  server: [{ required: true, message: '请输入电脑后端地址', trigger: 'blur' }],
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const customerAccount = { label: '顾客', username: 'customer01', password: 'customer123' }
const demoAccounts = isCustomerApk ? [customerAccount] : [
  { label: '系统管理员', username: 'admin', password: 'admin123' },
  { label: '门店店长', username: 'manager01', password: 'manager123' },
  { label: '技师', username: 'barber01', password: 'barber123' },
  customerAccount
]

function fill(a) {
  form.username = a.username
  form.password = a.password
}

function rememberServer() {
  if (!isCustomerApk || !form.server.trim()) return
  try { saveDemoServer(form.server) } catch { /* 注册页可重新填写地址。 */ }
}

async function onLogin() {
  await formRef.value.validate(async (valid) => {
    if (!valid || loading.value) return
    if (isCustomerApk) {
      try {
        auth.logout()
        saveDemoServer(form.server)
      } catch (error) {
        ElMessage.error(error.message)
        return
      }
    }
    loading.value = true
    try {
      const user = await auth.login(form.username, form.password)
      ElMessage.success(`欢迎，${user.username}`)
      if (user.role === 'CUSTOMER') router.replace('/customer/home')
      else router.replace('/admin')
    } catch (error) {
      if (error.message === '请使用顾客账号登录') ElMessage.error(error.message)
    } finally {
      loading.value = false
    }
  })
}
</script>

<template>
  <div class="login-page">
    <div class="login-card">
      <div class="brand">
        <div class="logo">✂️</div>
        <h1>剪爱 Jian.Ai</h1>
        <p class="subtitle">连锁理发门店预约平台</p>
      </div>

      <el-form :model="form" :rules="rules" ref="formRef" @submit.prevent="onLogin" size="large">
        <el-form-item v-if="isCustomerApk" label="电脑后端地址" label-position="top" prop="server">
          <el-input v-model="form.server" placeholder="http://192.168.1.10:8080" inputmode="url" autocapitalize="off" />
        </el-form-item>
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名" autocomplete="username" autocapitalize="off" :prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="密码" autocomplete="current-password" :prefix-icon="Lock" show-password @keyup.enter="onLogin" />
        </el-form-item>
        <el-button type="primary" class="login-btn" :loading="loading" @click="onLogin">登 录</el-button>
      </el-form>
      <p class="register-link"><router-link to="/password-reset" @click="rememberServer">忘记密码</router-link> · 还没有顾客账号？<router-link to="/register" @click="rememberServer">立即注册</router-link></p>

      <el-divider>{{ isCustomerApk ? '演示账号' : '演示账号（点击快速填充）' }}</el-divider>
      <div class="demo-accounts">
        <el-tag
          v-for="a in demoAccounts"
          :key="a.username"
          class="demo-tag"
          effect="plain"
          @click="fill(a)"
        >
          {{ a.label }}<br /><small>{{ a.username }} / {{ a.password }}</small>
        </el-tag>
      </div>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100dvh;
  box-sizing: border-box;
  padding: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #2b6cb0 0%, #1a365d 100%);
}
.login-card {
  width: 380px;
  max-width: 100%;
  box-sizing: border-box;
  background: #fff;
  border-radius: 16px;
  padding: 36px 32px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.25);
}
.brand { text-align: center; margin-bottom: 24px; }
.logo { font-size: 40px; }
.brand h1 { margin: 8px 0 0; font-size: 24px; color: #1a365d; }
.subtitle { margin: 4px 0 0; color: #909399; font-size: 13px; }
.register-link { margin: 18px 0 0; color: #606266; font-size: 14px; text-align: center; }
.register-link a { color: #2b6cb0; text-underline-offset: 3px; }
.login-btn { width: 100%; margin-top: 8px; }
.demo-accounts { display: flex; flex-wrap: wrap; gap: 8px; justify-content: center; }
.demo-tag { cursor: pointer; text-align: center; line-height: 1.4; padding: 6px 10px; }
.demo-tag small { color: #909399; }
</style>
