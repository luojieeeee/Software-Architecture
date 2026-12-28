<script setup>
import { ref, onMounted } from 'vue'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { ElMessageBox, ElMessage } from 'element-plus'
const auth = useAuthStore()
const users = ref([])
const busy = ref(false)
async function load() { users.value = await http.get('/api/v1/users') }
async function change(user) {
  if (busy.value) return
  const status = user.status === 1 ? 0 : 1
  busy.value = true
  try {
    await ElMessageBox.confirm(status === 0 ? '禁用后该账号的现有登录立即失效。' : '启用后需重新登录。', '修改账号状态')
    await http.post(`/api/v1/users/${user.id}/status`, null, { params: { status } })
    ElMessage.success('账号状态已更新')
    await load()
  } catch {
    // 请求错误由拦截器提示，取消确认时结束本次操作。
  } finally {
    busy.value = false
  }
}
onMounted(load)
</script>
<template>
  <div>
    <h2>账号管理</h2>
    <el-table :data="users">
      <el-table-column prop="username" label="用户名" /><el-table-column prop="nickname" label="昵称" />
      <el-table-column label="状态"><template #default="{ row }">{{ row.status === 1 ? '正常' : '已禁用' }}</template></el-table-column>
      <el-table-column label="操作"><template #default="{ row }"><el-button :disabled="busy || row.id === auth.user?.userId" @click="change(row)">{{ row.status === 1 ? '禁用' : '启用' }}</el-button></template></el-table-column>
    </el-table>
  </div>
</template>
