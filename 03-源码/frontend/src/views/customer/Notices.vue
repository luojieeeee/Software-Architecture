<script setup>
import { shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { inbox, readNotice } from '@/api/operations'
import { usePolling } from '@/composables/usePolling'
import { fmtDateTime } from '@/utils/format'

const router = useRouter()
const messages = shallowRef([])
const older = shallowRef([])
const hasMore = shallowRef(false)
const loading = shallowRef(false)
const opening = shallowRef(false)

async function refresh() {
  const data = await inbox(undefined, true)
  messages.value = data.messages
  if (!older.value.length) hasMore.value = data.messages.length === 30
}

async function more() {
  if (loading.value) return
  loading.value = true
  try {
    const items = older.value.length ? older.value : messages.value
    const data = await inbox(items.at(-1)?.id)
    older.value = [...older.value, ...data.messages]
    hasMore.value = data.messages.length === 30
  } catch { /* API feedback is shown centrally. */ }
  finally { loading.value = false }
}

async function open(message) {
  if (opening.value) return
  opening.value = true
  try {
    if (!message.readAt) await readNotice(message.id)
    await router.push(message.target === 'queue' ? '/customer/queue' : '/customer/my')
  } catch { /* Leave the message available for retry. */ }
  finally { opening.value = false }
}

usePolling(refresh, 6000)
</script>

<template>
  <section>
    <h2>消息中心</h2>
    <el-empty v-if="!messages.length" description="暂无消息" />
    <ul class="notices">
      <li v-for="message in [...messages, ...older]" :key="message.id" class="notice">
        <div><strong>{{ message.title }}</strong> <el-tag v-if="!message.readAt" size="small">未读</el-tag></div>
        <p>{{ message.body }}</p>
        <small>{{ fmtDateTime(message.createdAt) }}</small>
        <el-button link type="primary" :disabled="opening" @click="open(message)">查看{{ message.target === 'queue' ? '排队' : '订单' }}</el-button>
      </li>
    </ul>
    <el-button v-if="hasMore" :loading="loading" @click="more">加载较早消息</el-button>
  </section>
</template>

<style scoped>
.notices { list-style: none; padding: 0; display: grid; gap: 12px; }
.notice { background: white; border: 1px solid #e4e7ed; padding: 16px; border-radius: 8px; }
.notice p { overflow-wrap: anywhere; }
.notice small { margin-right: 12px; color: #606266; }
</style>
