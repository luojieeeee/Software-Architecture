<script setup>
import { shallowRef } from 'vue'
import { demoMessage } from '@/api/verification'
import { fmtDateTime } from '@/utils/format'

const id = shallowRef('')
const message = shallowRef(null)
const pending = shallowRef(false)
async function lookup() {
  if (!id.value.trim() || pending.value) return
  pending.value = true
  message.value = null
  try { message.value = await demoMessage(id.value.trim()) }
  catch { /* API feedback is shown centrally. */ }
  finally { pending.value = false }
}
</script>

<template>
  <el-card>
    <h2>演示短信收件箱</h2>
    <p>输入课堂演示顾客出示的请求编号。</p>
    <el-form inline @submit.prevent="lookup">
      <el-form-item label="请求编号"><el-input v-model.trim="id" maxlength="36" style="width: 330px" /></el-form-item>
      <el-button type="primary" native-type="submit" :loading="pending">查找</el-button>
    </el-form>
    <el-descriptions v-if="message" border>
      <el-descriptions-item label="手机号">{{ message.phoneMasked }}</el-descriptions-item>
      <el-descriptions-item label="验证码">{{ message.code }}</el-descriptions-item>
      <el-descriptions-item label="有效期至">{{ fmtDateTime(message.expiresAt) }}</el-descriptions-item>
    </el-descriptions>
  </el-card>
</template>
