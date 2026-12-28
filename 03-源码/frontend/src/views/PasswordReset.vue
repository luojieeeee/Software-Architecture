<script setup>
import { reactive, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PhoneCodeField from '@/components/PhoneCodeField.vue'
import { resetPassword } from '@/api/verification'
import { getDemoServer, isCustomerApk, saveDemoServer } from '@/api/demoServer'

const router = useRouter()
const form = reactive({ server: getDemoServer(), phone: '', password: '', confirmation: '' })
const proof = shallowRef(null)
const busy = shallowRef(false)

function prepareServer() {
  try {
    if (isCustomerApk) saveDemoServer(form.server)
    return true
  } catch (error) {
    ElMessage.error(error.message)
    return false
  }
}

async function submit() {
  if (!proof.value || busy.value || !prepareServer()) return
  if (!/^[\x21-\x7E]{8,64}$/.test(form.password) || form.password !== form.confirmation) {
    ElMessage.error('请输入 8–64 位英文字母、数字或符号，并确认两次密码一致')
    return
  }
  busy.value = true
  try {
    await resetPassword({ proof: proof.value, password: form.password })
    ElMessage.success('密码已重置，请重新登录')
    router.replace('/login')
  } catch { /* API feedback is shown centrally. */ }
  finally { busy.value = false }
}
</script>

<template>
  <main class="reset">
    <el-card>
      <h1>找回密码</h1>
      <p>使用已验证的手机号重置顾客账号密码。</p>
      <el-form label-position="top" :disabled="busy" @submit.prevent="submit">
        <el-form-item v-if="isCustomerApk" label="电脑后端地址"><el-input v-model="form.server" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model.trim="form.phone" inputmode="tel" autocomplete="tel" maxlength="11" /></el-form-item>
        <PhoneCodeField v-model="proof" :phone="form.phone" purpose="RESET" :prepare="prepareServer" />
        <el-form-item label="新密码"><el-input v-model="form.password" type="password" autocomplete="new-password" maxlength="64" /></el-form-item>
        <el-form-item label="确认新密码"><el-input v-model="form.confirmation" type="password" autocomplete="new-password" maxlength="64" /></el-form-item>
        <el-button native-type="submit" type="primary" :loading="busy" :disabled="!proof">重置密码</el-button>
        <router-link class="back" to="/login">返回登录</router-link>
      </el-form>
    </el-card>
  </main>
</template>

<style scoped>
.reset { max-width: 450px; margin: 24px auto; padding: 16px; }
.back { margin-left: 16px; }
</style>
