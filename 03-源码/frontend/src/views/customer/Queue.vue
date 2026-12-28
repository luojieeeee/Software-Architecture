<template>
  <div>
    <h2 class="page-title">排队叫号</h2>

    <!-- 我的排队：取号后常驻显示，被叫号时醒目提醒 -->
    <el-card v-if="myTicket" class="my-ticket">
      <div class="mt-head">
        <span class="mt-no">我的票号 <b>{{ myTicket.ticketNo }}</b></span>
        <el-tag :type="qTag(myTicket.status)" effect="dark">{{ qLabel(myTicket.status) }}</el-tag>
      </div>
      <div class="mt-body">
        <div v-if="position">排队顺位：第 <b>{{ position }}</b> 位</div>
        <div>服务技师 {{ barberName(myTicket.barberId) }}</div>
        <div v-if="myTicket.calledAt">叫号时间 {{ fmtDateTime(myTicket.calledAt) }}</div>
        <div v-if="myTicket.status === 3">预计结束 {{ fmtDateTime(myTicket.serviceEndsAt) }}</div>
      </div>
      <el-alert
        v-if="myTicket.status === 2"
        title="轮到您了！请前往对应技师处准备服务"
        type="warning" :closable="false" show-icon style="margin-top: 12px;"
      />
    </el-card>
    <el-alert
      v-else
      :closable="false" type="info"
      title="现场顾客可在此取号。已有预约请到「我的预约」签到。"
      style="margin-bottom: 16px;"
    />

    <el-row :gutter="16">
      <el-col :xs="24" :md="10">
        <el-card header="到店签到取号">
          <el-form label-width="80px">
            <el-form-item label="门店">
              <el-select v-model="form.storeId" placeholder="选择门店" @change="onStore">
                <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="技师">
              <el-select v-model="form.barberId" placeholder="选择技师" :disabled="!form.storeId">
                <el-option v-for="b in barbers" :key="b.id" :label="`${b.name}（${b.levelLabel}）`" :value="b.id" />
              </el-select>
            </el-form-item>
            <el-button type="primary" :loading="checking" :disabled="hasActiveTicket" @click="doCheckin">
              {{ hasActiveTicket ? '您已有进行中的排队' : '签到取号' }}
            </el-button>
          </el-form>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="14">
        <el-card header="当前队列进度">
          <el-form inline class="filter">
            <el-form-item label="门店">
              <el-select v-model="qStore" placeholder="全部门店" clearable @change="loadQueue()" style="width: 180px;">
                <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
              </el-select>
            </el-form-item>
            <el-button :icon="Refresh" @click="loadQueue()">刷新</el-button>
          </el-form>
          <el-table :data="queue" v-loading="loading" empty-text="当前暂无排队">
            <el-table-column prop="ticketNo" label="票号" width="120" />
            <el-table-column prop="seqNo" label="取号序号" width="96" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="qTag(row.status)">{{ qLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="签到时间" min-width="140">
              <template #default="{ row }">{{ fmtDateTime(row.checkinAt) }}</template>
            </el-table-column>
            <el-table-column label="叫号时间" min-width="140">
              <template #default="{ row }">{{ row.calledAt ? fmtDateTime(row.calledAt) : '—' }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, inject, onMounted, reactive, ref } from 'vue'
import { listOpenStores } from '@/api/store'
import { listBookable } from '@/api/barber'
import { checkin, getQueue } from '@/api/queue'
import { QUEUE_STATUS } from '@/config'
import { fmtDateTime } from '@/utils/format'
import { usePolling } from '@/composables/usePolling'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const { ticket: myTicket, refreshTicket } = inject('customerQueue')
const stores = ref([])
const barbers = ref([])
const queue = ref([])
const loading = ref(false)
const checking = ref(false)
const qStore = ref(null)
const form = reactive({ storeId: null, barberId: null })
const hasActiveTicket = computed(() => [1, 2, 3].includes(myTicket.value?.status))
const position = computed(() => {
  if (myTicket.value?.status !== 1) return 0
  const lane = queue.value.filter((row) => row.barberId === myTicket.value.barberId && row.status === 1)
  return lane.findIndex((row) => row.id === myTicket.value.id) + 1
})
let queueRequest = 0

function qLabel(status) { return QUEUE_STATUS[status]?.label || status }
function qTag(status) { return QUEUE_STATUS[status]?.type || 'info' }

function barberName(id) {
  return barbers.value.find((barber) => barber.id === id)?.name || ('技师 #' + id)
}

async function onStore() {
  form.barberId = null
  const storeId = form.storeId
  const result = await listBookable({ storeId, serviceId: 0 })
  if (storeId === form.storeId) barbers.value = result
}

async function loadQueue(silent = false) {
  const request = ++queueRequest
  if (!silent) loading.value = true
  try {
    const result = await getQueue(qStore.value, silent)
    if (request === queueRequest) queue.value = result
  } finally {
    if (request === queueRequest) loading.value = false
  }
}

async function doCheckin() {
  if (!form.storeId || !form.barberId) {
    ElMessage.warning('请先选择门店与技师')
    return
  }
  checking.value = true
  try {
    const result = await checkin({ ...form })
    qStore.value = result.storeId
    ElMessage.success('取号成功 · ' + result.ticketNo)
    await Promise.all([loadQueue(), refreshTicket()])
  } finally {
    checking.value = false
  }
}

onMounted(async () => {
  stores.value = await listOpenStores()
})
usePolling(() => loadQueue(true))
</script>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.filter { margin-bottom: 12px; }
.my-ticket { margin-bottom: 16px; border: 1px solid #f0c78a; background: #fffaf0; }
.mt-head { display: flex; justify-content: space-between; align-items: center; }
.mt-no { font-size: 16px; color: #1a365d; }
.mt-body { margin-top: 10px; font-size: 14px; line-height: 1.9; color: #303133; }
</style>
