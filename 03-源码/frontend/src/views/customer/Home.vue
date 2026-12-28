<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { listOpenStores } from '@/api/store'
import { listBookable } from '@/api/barber'
import { fmtTime } from '@/utils/format'

const stores = ref([])
const barbers = ref([])
const barberVisible = ref(false)
const currentStoreName = ref('')
const currentStoreId = ref(null)
const router = useRouter()
let generation = 0

function book(storeId, barberId) {
  barberVisible.value = false
  router.push({ path: '/customer/book', query: { storeId, ...(barberId ? { barberId } : {}) } })
}

async function loadStores() {
  stores.value = await listOpenStores()
}
async function loadBarbers(storeId) {
  const request = ++generation
  currentStoreId.value = storeId
  barbers.value = []
  const s = stores.value.find((x) => x.id === storeId)
  currentStoreName.value = s?.name || ''
  try {
    const result = await listBookable({ storeId, serviceId: 0 })
    if (request !== generation) return
    barbers.value = result
  } catch {
    if (request !== generation) return
  }
  barberVisible.value = true
}

onMounted(loadStores)
</script>

<template>
  <div>
    <h2 class="page-title">门店与技师</h2>
    <el-row :gutter="16">
      <el-col v-for="s in stores" :key="s.id" :xs="24" :sm="12" :md="8" class="mb">
        <el-card shadow="hover" class="store-card" @click="loadBarbers(s.id)">
          <div class="store-head">
            <span class="store-name">{{ s.name }}</span>
            <el-tag :type="s.status === 1 ? 'success' : 'danger'" size="small">{{ s.statusLabel }}</el-tag>
          </div>
          <div class="store-meta">
            <div>📍 {{ s.address || '—' }}</div>
            <div>🕐 {{ fmtTime(s.openTime) }} - {{ fmtTime(s.closeTime) }}{{ s.overnight ? '（次日）' : '' }}</div>
            <div>📞 {{ s.phone || '—' }}</div>
            <div>👤 门店编号 {{ s.code }}</div>
          </div>
          <el-button text type="primary" size="small" @click.stop="loadBarbers(s.id)">
            查看技师 →
          </el-button>
          <el-button type="primary" size="small" @click.stop="book(s.id)">预约本店</el-button>
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="barberVisible" :title="`${currentStoreName} · 可预约技师`" :width="'min(720px, 92vw)'">
      <el-empty v-if="!barbers.length" description="暂无可预约技师" />
      <el-row :gutter="12">
        <el-col v-for="b in barbers" :key="b.id" :span="12" class="mb">
          <el-card shadow="hover">
            <div class="barber-row">
              <div>
                <div class="barber-name">{{ b.name }} <el-tag size="small">{{ b.levelLabel }}</el-tag></div>
                <div class="barber-meta">⭐ {{ b.rating ?? '—' }} · 服务 {{ b.totalServiceCount }} 次</div>
                <div class="barber-meta">状态 {{ b.serving ? '服务中' : '空闲' }}</div>
              </div>
              <el-tag :type="b.bookable ? 'success' : 'info'" effect="light">
                {{ b.bookable ? '可预约' : '不可约' }}
              </el-tag>
            </div>
            <el-button type="primary" size="small" :disabled="!b.bookable" @click="book(currentStoreId, b.id)">预约该技师</el-button>
          </el-card>
        </el-col>
      </el-row>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.mb { margin-bottom: 16px; }
.store-card { cursor: pointer; }
.store-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.store-name { font-size: 16px; font-weight: 700; }
.store-meta { font-size: 13px; color: #606266; line-height: 1.9; }
.barber-row { display: flex; justify-content: space-between; align-items: center; }
.barber-name { font-weight: 600; }
.barber-meta { font-size: 12px; color: #909399; margin-top: 4px; }
</style>
