<script setup>
import { reactive, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import PhoneCodeField from '@/components/PhoneCodeField.vue'
import { getDemoServer, isCustomerApk, saveDemoServer } from '@/api/demoServer'

const router = useRouter()
const auth = useAuthStore()
const formRef = shallowRef()
const submitting = shallowRef(false)
const proof = shallowRef(null)
const form = reactive({
  server: isCustomerApk ? getDemoServer() : '',
  username: '',
  phone: '',
  password: '',
  confirmPassword: ''
})
const rules = {
  server: [{ required: true, message: '请输入电脑后端地址', trigger: 'blur' }],
  username: [{ required: true, pattern: /^[A-Za-z0-9_]{4,32}$/, message: '用户名须为 4–32 位字母、数字或下划线', trigger: 'blur' }],
  phone: [{ required: true, pattern: /^1[3-9][0-9]{9}$/, message: '请输入有效的 11 位手机号', trigger: 'blur' }],
  password: [{ required: true, pattern: /^[\x21-\x7E]{8,64}$/, message: '密码须为 8–64 位字母、数字或英文符号', trigger: 'blur' }],
  confirmPassword: [{
    validator: (_rule, value, callback) => {
      callback(value && value === form.password ? undefined : new Error('两次输入的密码不一致'))
    },
    trigger: 'blur'
  }]
}

function prepareServer() {
  if (!isCustomerApk) return true
  try {
    saveDemoServer(form.server)
    return true
  } catch (error) {
    ElMessage.error(error.message)
    return false
  }
}

async function submit() {
  if (submitting.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid || submitting.value) return
  if (!proof.value || !prepareServer()) return
  submitting.value = true
  try {
    await auth.register({ registration: {
      username: form.username,
      phone: form.phone,
      password: form.password,
      confirmPassword: form.confirmPassword
    }, proof: proof.value })
    ElMessage.success('注册成功，欢迎加入剪爱')
    router.replace('/customer/home')
  } catch {
    // 请求错误由统一拦截器展示，保留表单供顾客修正或重试。
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="register-page">
    <section class="register-card">
      <h1>顾客注册</h1>
      <p class="intro">注册成为普通会员，可预约理发并查看消费记录。</p>
      <el-form ref="formRef" :model="form" :rules="rules" :disabled="submitting" label-position="top" size="large" @submit.prevent="submit">
        <el-form-item v-if="isCustomerApk" label="电脑后端地址" prop="server">
          <el-input v-model="form.server" placeholder="http://192.168.1.10:8080" inputmode="url" autocapitalize="off" />
        </el-form-item>
        <el-form-item label="用户名" prop="username">
          <el-input v-model.trim="form.username" placeholder="4–32 位字母、数字或下划线" maxlength="32" autocomplete="username" autocapitalize="off" :spellcheck="false" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model.trim="form.phone" placeholder="11 位手机号" maxlength="11" type="tel" autocomplete="tel" />
        </el-form-item>
        <PhoneCodeField v-model="proof" :phone="form.phone" purpose="REGISTER" :prepare="prepareServer" />
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" placeholder="8–64 位字母、数字或英文符号" maxlength="64" autocomplete="new-password" show-password />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="form.confirmPassword" type="password" placeholder="再次输入密码" maxlength="64" autocomplete="new-password" show-password />
        </el-form-item>
        <el-button class="submit" type="primary" native-type="submit" :loading="submitting" :disabled="!proof">注册并登录</el-button>
      </el-form>
      <p class="signin">已有账号？<router-link to="/login">返回登录</router-link></p>
    </section>
  </main>
</template>

<style scoped>
.register-page { min-height: 100dvh; box-sizing: border-box; padding: 24px 16px; display: flex; align-items: center; justify-content: center; background: linear-gradient(135deg, #2b6cb0, #1a365d); }
.register-card { width: 100%; max-width: 400px; min-width: 0; box-sizing: border-box; padding: 28px 24px; border-radius: 16px; background: #fff; box-shadow: 0 20px 60px rgba(0, 0, 0, .25); }
h1 { margin: 0; color: #1a365d; font-size: 24px; }
.intro { margin: 10px 0 20px; color: #606266; font-size: 13px; line-height: 1.6; }
.submit { width: 100%; margin-top: 6px; }
.signin { margin: 18px 0 0; text-align: center; color: #606266; font-size: 14px; }
.signin a { color: #2b6cb0; text-underline-offset: 3px; }
</style>
