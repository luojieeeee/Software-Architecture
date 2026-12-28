<template>
  <div>
    <h2 class="page-title">技师评价</h2>
    <el-card>
      <el-form :inline="true" class="filters">
        <el-form-item label="技师">
          <el-select v-model="barberId" placeholder="选择技师" filterable clearable style="width:220px;" @change="onBarberChange">
            <el-option v-for="b in barbers" :key="b.id" :label="`#${b.id} ${b.name}`" :value="b.id" />
          </el-select>
        </el-form-item>
        <el-button :icon="Refresh" @click="loadReviews">刷新</el-button>
      </el-form>

      <el-alert
        v-if="barberId == null"
        type="info"
        :closable="false"
        title="请选择一名技师查看其服务评价（FR-06）。"
        style="margin-bottom:12px;"
      />

      <template v-else>
        <div class="summary">
          <span>评价数：<b>{{ reviews.length }}</b></span>
          <span>平均分：<el-rate :model-value="avgScore" disabled show-score score-template="{value}" /></span>
        </div>

        <el-table :data="reviews" v-loading="loading" empty-text="该技师暂无评价">
          <el-table-column label="评分" width="180">
            <template #default="{ row }"><el-rate :model-value="row.score" disabled /></template>
          </el-table-column>
          <el-table-column prop="content" label="评价内容" min-width="240" show-overflow-tooltip />
          <el-table-column prop="memberId" label="会员ID" width="100" />
          <el-table-column prop="createdAt" label="评价时间" width="180" />
        </el-table>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { listBookable } from '@/api/barber'
import { listReviewsByBarber } from '@/api/review'
import { Refresh } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const barbers = ref([])
const barberId = ref(null)
const reviews = ref([])
const loading = ref(false)

const avgScore = computed(() => {
  if (!reviews.value.length) return 0
  const sum = reviews.value.reduce((a, r) => a + (r.score || 0), 0)
  return Math.round((sum / reviews.value.length) * 10) / 10
})

async function loadBarbers() {
  // 店长限定本店，管理员可看全部
  const params = { serviceId: 0 }
  if (auth.user?.storeId) params.storeId = auth.user.storeId
  try {
    barbers.value = await listBookable(params)
  } catch (e) { /* 拦截器已提示 */ }
}

async function loadReviews() {
  if (barberId.value == null) { reviews.value = []; return }
  loading.value = true
  try {
    reviews.value = await listReviewsByBarber(barberId.value)
  } finally {
    loading.value = false
  }
}

function onBarberChange() { loadReviews() }

onMounted(() => { loadBarbers() })
</script>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.filters { margin-bottom: 12px; }
.summary { display: flex; align-items: center; gap: 28px; margin-bottom: 12px; color: #303133; font-size: 14px; }
.summary .el-rate { display: inline-flex; vertical-align: middle; }
</style>
