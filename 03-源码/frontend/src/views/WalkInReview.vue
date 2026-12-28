<script setup>
import { reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import http from '@/api/http'
import { ElMessage } from 'element-plus'
const route = useRoute()
const receipt = ref(null)
const error = ref('')
const busy = ref(false)
const form = reactive({ score: 5, content: '' })
let generation = 0
watch(() => route.params.token, async (token) => {
  const request = ++generation
  receipt.value = null
  error.value = ''
  try {
    const result = await http.get(`/api/v1/walk-in-reviews/${token}`, { skipAuth: true })
    if (request === generation) receipt.value = result
  } catch {
    if (request === generation) error.value = '该评价链接无法使用，请向门店核对。'
  }
}, { immediate: true })
async function submit() {
  if (busy.value || !receipt.value?.completed || receipt.value.reviewed) return
  busy.value = true
  try {
    await http.post(`/api/v1/walk-in-reviews/${route.params.token}`, { ...form }, { skipAuth: true })
    receipt.value.reviewed = true
    ElMessage.success('感谢您的评价')
  } finally { busy.value = false }
}
</script>
<template>
  <main class="receipt">
    <el-card>
      <h1>服务评价</h1>
      <el-alert v-if="error" :title="error" type="warning" :closable="false" />
      <template v-if="receipt">
        <p>{{ receipt.storeName }} · {{ receipt.barberName }}</p><p>{{ receipt.serviceName }}</p>
        <el-result v-if="receipt.reviewed" icon="success" title="已收到您的评价" />
        <el-alert v-else-if="!receipt.completed" title="服务结束并结清款项后可评价" type="info" :closable="false" />
        <el-form v-else @submit.prevent="submit">
          <p>评价自愿填写，可直接关闭页面。</p>
          <el-form-item label="评分"><el-rate v-model="form.score" /></el-form-item>
          <el-form-item><el-input v-model="form.content" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="分享服务体验（选填）" /></el-form-item>
          <el-button native-type="submit" type="primary" :loading="busy">提交评价</el-button>
        </el-form>
      </template>
    </el-card>
  </main>
</template>
<style scoped>
.receipt { max-width: 520px; margin: 32px auto; padding: 16px; }
h1 { font-size: 22px; }
</style>
