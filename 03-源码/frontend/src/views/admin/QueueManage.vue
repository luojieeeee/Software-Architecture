<script setup>
import { computed, onMounted, ref, reactive } from 'vue'
import { checkin, getQueue, callTicket, skipTicket, startWalkInProject, finishWalkIn } from '@/api/queue'
import { listOnSale } from '@/api/service'
import { getAppointmentByNo, startService, completeAppointment } from '@/api/appointment'
import { listBookable } from '@/api/barber'
import { listOpenStores } from '@/api/store'
import { QUEUE_STATUS } from '@/config'
import { fmtDateTime } from '@/utils/format'
import { usePolling } from '@/composables/usePolling'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const checkinVisible = ref(false)
const walkIn = reactive({ storeId: null, barberId: null, memberId: null })
const availableBarbers = ref([])
let barberRequest = 0
async function changeWalkInStore() {
  const request = ++barberRequest
  walkIn.barberId = null
  availableBarbers.value = []
  if (!walkIn.storeId) return
  const result = await listBookable({ storeId: walkIn.storeId })
  if (request === barberRequest) availableBarbers.value = result
}
async function enqueueWalkIn() {
  if (acting.value || !walkIn.storeId || !walkIn.barberId) return
  acting.value = true
  try {
    const ticket = await checkin({ ...walkIn })
    ElMessage.success(`已登记 ${ticket.ticketNo}`)
    checkinVisible.value = false
    await load()
  } finally {
    acting.value = false
  }
}
const stores = ref([])
const queue = ref([])
const storeId = ref(null)
const loading = ref(false)
const acting = ref(false)
const projects = ref([])
const projectVisible = ref(false)
const projectId = ref(null)
const projectTicket = ref(null)
let request = 0

const callableIds = computed(() => {
  const blocked = new Set(queue.value.filter((row) => row.status === 2 || row.status === 3).map((row) => row.barberId))
  const ids = new Set()
  for (const row of queue.value) {
    if (row.status !== 1 || blocked.has(row.barberId)) continue
    ids.add(row.id)
    blocked.add(row.barberId)
  }
  return ids
})

function qLabel(status) { return QUEUE_STATUS[status]?.label || status }
function qTag(status) { return QUEUE_STATUS[status]?.type || 'info' }

async function load(silent = false) {
  const generation = ++request
  if (!silent) loading.value = true
  try {
    const result = await getQueue(storeId.value, silent)
    if (generation === request) queue.value = result
  } finally {
    if (generation === request) loading.value = false
  }
}

async function act(row, action) {
  if (acting.value) return
  acting.value = true
  try {
    if (action === 'call') {
      await callTicket(row.id)
      ElMessage.success('已呼叫 ' + row.ticketNo)
    } else if (action === 'skip') {
      await skipTicket(row.id)
      ElMessage.success('已跳过 ' + row.ticketNo)
    } else if (row.appointmentNo) {
      const appointment = await getAppointmentByNo(row.appointmentNo)
      if (action === 'start') await startService(appointment.id)
      else {
        await completeAppointment(appointment.id)
        ElMessage.success('服务已结束，请核对付款状态')
      }
    } else if (action === 'start') {
      projects.value = await listOnSale()
      projectTicket.value = row.id
      projectId.value = null
      projectVisible.value = true
    } else {
      await finishWalkIn(row.id)
    }
  } catch {
    // Requests report business errors through the response interceptor.
  } finally {
    acting.value = false
    await load(true).catch(() => {})
  }
}

async function startProject() {
  if (acting.value || !projectId.value) return
  acting.value = true
  try {
    await startWalkInProject(projectTicket.value, projectId.value)
    projectVisible.value = false
    ElMessage.success('服务已开始')
  } finally {
    acting.value = false
    await load(true)
  }
}

async function autoCall() {
  const next = queue.value.find((row) => callableIds.value.has(row.id))
  if (!next) { ElMessage.info('当前没有可叫号的顾客'); return }
  await act(next, 'call')
}

onMounted(async () => {
  stores.value = await listOpenStores()
})
usePolling(() => !acting.value && load(true))
</script>

<template>
  <div>
    <h2 class="page-title">排队叫号管理</h2>
    <el-card>
      <el-form inline class="filters">
        <el-form-item label="门店">
          <el-select v-model="storeId" placeholder="全部门店" clearable @change="load()" style="width:200px;">
            <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="checkinVisible = true">登记现场顾客</el-button>
          <el-button :icon="Refresh" @click="load()">刷新</el-button>
          <el-button type="primary" plain @click="autoCall">叫下一位</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="queue" v-loading="loading" empty-text="当前队列为空">
        <el-table-column prop="ticketNo" label="票号" width="140" />
        <el-table-column prop="seqNo" label="取号序号" width="90" />
        <el-table-column prop="storeId" label="门店" width="80" />
        <el-table-column prop="barberId" label="技师" width="80" />
        <el-table-column prop="appointmentNo" label="关联预约" width="170" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><el-tag :type="qTag(row.status)">{{ qLabel(row.status) }}</el-tag></template>
        </el-table-column>

        <el-table-column label="签到时间" min-width="150">
          <template #default="{ row }">{{ fmtDateTime(row.checkinAt) }}</template>
        </el-table-column>
        <el-table-column label="叫号时间" min-width="150">
          <template #default="{ row }">{{ row.calledAt ? fmtDateTime(row.calledAt) : '—' }}</template>
        </el-table-column>
        <el-table-column label="预计结束" min-width="150">
          <template #default="{ row }">{{ row.serviceEndsAt ? fmtDateTime(row.serviceEndsAt) : '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="230">
          <template #default="{ row }">
            <el-button v-if="row.status === 1" size="small" type="warning"
              :disabled="!callableIds.has(row.id) || acting" @click="act(row, 'call')">叫号</el-button>
            <template v-if="row.status === 2">
              <el-button size="small" type="primary" :disabled="acting" @click="act(row, 'start')">开始服务</el-button>
              <el-button size="small" text :disabled="acting" @click="act(row, 'call')">重叫</el-button>
              <el-button size="small" text type="danger" :disabled="acting" @click="act(row, 'skip')">跳过</el-button>
            </template>
            <el-button v-if="row.status === 3" size="small" type="success"
              :disabled="acting" @click="act(row, 'finish')">完成服务</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
    <el-dialog v-model="checkinVisible" title="登记现场顾客" width="min(440px, 92vw)">
      <el-form label-width="90px">
        <el-form-item label="门店"><el-select v-model="walkIn.storeId" @change="changeWalkInStore"><el-option v-for="store in stores" :key="store.id" :label="store.name" :value="store.id" /></el-select></el-form-item>
        <el-form-item label="技师"><el-select v-model="walkIn.barberId" :disabled="!walkIn.storeId"><el-option v-for="barber in availableBarbers" :key="barber.id" :label="barber.name" :value="barber.id" /></el-select></el-form-item>
        <el-form-item label="会员 ID"><el-input-number v-model="walkIn.memberId" :min="1" :precision="0" placeholder="选填会员 ID" /></el-form-item>
        <p>已有会员可填档案 ID 关联账户，未关联会员按普通价格现场结算。</p>
      </el-form>
      <template #footer><el-button @click="checkinVisible = false">关闭</el-button><el-button type="primary" :loading="acting" :disabled="!walkIn.barberId" @click="enqueueWalkIn">登记取号</el-button></template>
    </el-dialog>
    <el-dialog v-model="projectVisible" title="选择本次服务项目" width="min(440px, 92vw)">
      <el-select v-model="projectId" placeholder="选择现有服务项目" style="width:100%">
        <el-option v-for="project in projects" :key="project.id" :value="project.id" :label="`${project.name} · ${project.durationMinutes} 分钟 · ¥${project.price}`" />
      </el-select>
      <template #footer>
        <el-button @click="projectVisible = false">取消</el-button>
        <el-button type="primary" :loading="acting" :disabled="!projectId" @click="startProject">开始服务</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.filters { margin-bottom: 12px; }
</style>
