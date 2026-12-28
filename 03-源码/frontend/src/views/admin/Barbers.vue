<template>
  <div>
    <h2 class="page-title">技师管理</h2>
    <el-card>
      <el-form inline class="filters">
        <el-form-item label="门店">
          <el-select v-model="storeId" :placeholder="storeLocked ? '本门店' : '全部门店'" :disabled="storeLocked" clearable @change="reload" style="width:180px;">
            <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="在岗状态">
          <el-select v-model="status" placeholder="全部状态" clearable @change="reload" style="width:140px;">
            <el-option label="在岗" :value="1" />
            <el-option label="休息（已下班）" :value="0" />
            <el-option label="已离职" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item label="搜索">
          <el-input v-model="keyword" placeholder="姓名 / 手机号" clearable style="width:180px;" @keyup.enter="reload" @clear="reload" />
        </el-form-item>
        <el-button :icon="Refresh" @click="reload">刷新</el-button>
        <el-button type="primary" @click="openCreate">新增技师</el-button>
      </el-form>

      <el-alert type="info" :closable="false" show-icon class="tip">
        管理端展示<b>全部状态</b>的技师（在岗 / 休息 / 离职）；顾客端「选择技师」只展示<b>在岗</b>技师。
        技师下班后信息不丢失，历史预约、评价与业绩照常可查，可随时重新上岗。
      </el-alert>

      <el-table :data="barbers" v-loading="loading" empty-text="暂无技师">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="name" label="姓名" width="110" />
        <el-table-column prop="phone" label="手机号" width="130" />
        <el-table-column label="职级" width="100">
          <template #default="{ row }"><el-tag size="small">{{ row.levelLabel }}</el-tag></template>
        </el-table-column>
        <el-table-column label="在岗状态" width="110">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ row.serving ? '服务中' : row.status === 1 ? '空闲' : row.statusLabel }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="rating" label="评分" width="90" />
        <el-table-column prop="totalServiceCount" label="服务次数" width="100" />
        <el-table-column label="可预约" width="90">
          <template #default="{ row }"><el-tag :type="row.bookable ? 'success' : 'info'" effect="plain" size="small">{{ row.bookable ? '是' : '否' }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" min-width="300">
          <template #default="{ row }">
            <template v-if="row.status === 2">
              <span class="muted">已离职（终态，仅留档）</span>
            </template>
            <template v-else>
              <el-button v-if="row.status === 1" size="small" type="warning" @click="doAction(row, 'clock-out')">下班</el-button>
              <el-button v-else size="small" type="success" @click="doAction(row, 'clock-in')">上班</el-button>
              <el-button v-if="auth.hasPerm('barber:manage')" size="small" @click="openSchedule(row)">排班</el-button>
              <el-button v-if="row.level < 4" size="small" @click="promote(row)">晋升</el-button>
              <el-button size="small" type="danger" plain @click="doAction(row, 'resign')">离职</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        class="pager"
        layout="total, sizes, prev, pager, next"
        :total="total"
        v-model:current-page="current"
        v-model:page-size="size"
        :page-sizes="[10, 20, 50]"
        @current-change="load"
        @size-change="reload" />
    </el-card>

    <el-dialog v-model="schedule.visible" :title="`${schedule.name}的排班`" width="440px">
      <el-form label-width="90px">
        <el-form-item label="营业日期">
          <el-date-picker v-model="schedule.date" type="date" value-format="YYYY-MM-DD"
            :clearable="false" :disabled="schedule.saving" @change="loadSchedule" />
        </el-form-item>
        <div v-loading="schedule.loading">
          <el-form-item label="排班方式">
            <el-select v-model="schedule.mode" :disabled="!schedule.loaded || schedule.saving">
              <el-option label="沿用门店营业时段" value="STORE_HOURS" />
              <el-option label="自定义时段" value="CUSTOM" />
              <el-option label="休息" value="DAY_OFF" />
            </el-select>
          </el-form-item>
          <template v-if="schedule.mode === 'CUSTOM'">
            <el-form-item label="开始时间">
              <el-time-picker v-model="schedule.startTime" format="HH:mm" value-format="HH:mm:ss" :disabled="schedule.saving" />
            </el-form-item>
            <el-form-item label="结束时间">
              <el-time-picker v-model="schedule.endTime" format="HH:mm" value-format="HH:mm:ss" :disabled="schedule.saving" />
            </el-form-item>
          </template>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="schedule.visible = false">关闭</el-button>
        <el-button type="primary" :disabled="!schedule.loaded || schedule.loading" :loading="schedule.saving"
          @click="submitSchedule">保存排班</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="dlg.visible" title="新增技师" width="420px">
      <el-form label-width="90px">
        <el-form-item label="所属门店">
          <el-select v-model="dlg.storeId" :disabled="storeLocked" style="width:100%" placeholder="请选择门店">
            <el-option v-for="s in stores" :key="s.id" :label="s.name" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="姓名"><el-input v-model="dlg.name" placeholder="如：张伟" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="dlg.phone" placeholder="11 位手机号" /></el-form-item>
        <el-form-item label="初始职级">
          <el-select v-model="dlg.level" style="width:100%">
            <el-option v-for="l in levels" :key="l.value" :label="l.label" :value="l.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg.visible=false">取消</el-button>
        <el-button type="primary" :loading="dlg.submitting" @click="submitCreate">建档</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { pageBarbers, createBarber, getBarberSchedule, saveBarberSchedule } from '@/api/barber'
import { listOpenStores } from '@/api/store'
import { useAuthStore } from '@/stores/auth'
import { Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'

const auth = useAuthStore()
const stores = ref([])
const barbers = ref([])
const storeId = ref(null)
const status = ref(null)
const keyword = ref('')
const loading = ref(false)
const current = ref(1)
const size = ref(10)
const total = ref(0)

// 店长数据级隔离：只能看本店，后端亦强制收敛（跨店返回 5006）
const storeLocked = computed(() => auth.user?.role === 'MANAGER')
const levels = [
  { value: 'APPRENTICE', label: '学徒' },
  { value: 'BARBER', label: '技师' },
  { value: 'SENIOR', label: '资深技师' },
  { value: 'DIRECTOR', label: '总监' }
]
const levelNames = ['', 'APPRENTICE', 'BARBER', 'SENIOR', 'DIRECTOR']
const schedule = reactive({
  visible: false, barberId: null, name: '', date: '', mode: 'STORE_HOURS',
  startTime: null, endTime: null, loading: false, loaded: false, saving: false
})
let scheduleRequest = 0

function openSchedule(row) {
  schedule.barberId = row.id
  schedule.name = row.name
  schedule.date = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Shanghai' }).format(new Date())
  schedule.visible = true
  loadSchedule()
}

async function loadSchedule() {
  const request = ++scheduleRequest
  schedule.loading = true
  schedule.loaded = false
  try {
    const data = await getBarberSchedule(schedule.barberId, schedule.date)
    if (request !== scheduleRequest) return
    schedule.mode = data.mode
    schedule.startTime = data.startTime || null
    schedule.endTime = data.endTime || null
    schedule.loaded = true
  } catch {
    // HTTP 层展示错误
  } finally {
    if (request === scheduleRequest) schedule.loading = false
  }
}

async function submitSchedule() {
  if (schedule.mode === 'CUSTOM' && (!schedule.startTime || !schedule.endTime)) {
    ElMessage.warning('请选择开始和结束时间')
    return
  }
  schedule.saving = true
  try {
    await saveBarberSchedule(schedule.barberId, schedule.date, {
      mode: schedule.mode, startTime: schedule.startTime, endTime: schedule.endTime
    })
    ElMessage.success('排班已保存')
    schedule.visible = false
  } catch {
    // HTTP 层展示错误
  } finally {
    schedule.saving = false
  }
}

function statusType(s) {
  if (s === 1) return 'success'
  if (s === 2) return 'danger'
  return 'info'
}

async function load() {
  loading.value = true
  try {
    const params = { current: current.value, size: size.value }
    if (storeId.value) params.storeId = storeId.value
    if (status.value !== null && status.value !== '') params.status = status.value
    if (keyword.value) params.keyword = keyword.value
    const res = await pageBarbers(params)
    barbers.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function reload() {
  current.value = 1
  load()
}

const labels = { 'clock-in': '上班', 'clock-out': '下班', resign: '离职' }
async function doAction(row, type) {
  if (type === 'resign') {
    await ElMessageBox.confirm(`确认将 ${row.name} 标记为离职？离职为终态，不可恢复。`, '提示', { type: 'warning' })
  }
  await http.post(`/api/v1/barbers/${row.id}/${type}`)
  ElMessage.success(`${row.name} 已${labels[type]}`)
  load()
}

async function promote(row) {
  const next = levelNames[row.level + 1]
  await ElMessageBox.confirm(`确认将 ${row.name} 晋升为「${levels.find(l => l.value === next).label}」？`, '提示', { type: 'warning' })
  await http.post(`/api/v1/barbers/${row.id}/promote`, null, { params: { level: next } })
  ElMessage.success(`${row.name} 已晋升`)
  load()
}

const dlg = reactive({ visible: false, storeId: null, name: '', phone: '', level: 'BARBER', submitting: false })
function openCreate() {
  dlg.storeId = storeId.value || (storeLocked.value ? auth.user?.storeId : null) || stores.value[0]?.id || null
  dlg.name = ''
  dlg.phone = ''
  dlg.level = 'BARBER'
  dlg.visible = true
}
async function submitCreate() {
  if (!dlg.storeId || !dlg.name || !dlg.phone) return ElMessage.warning('请填写完整信息')
  dlg.submitting = true
  try {
    await createBarber({ storeId: dlg.storeId, name: dlg.name, phone: dlg.phone, level: dlg.level })
    ElMessage.success('技师建档成功（初始为「休息」，点击「上班」后开放预约）')
    dlg.visible = false
    reload()
  } finally {
    dlg.submitting = false
  }
}

onMounted(async () => {
  stores.value = await listOpenStores()
  if (storeLocked.value && auth.user?.storeId) storeId.value = auth.user.storeId
  load()
})
</script>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.filters { margin-bottom: 12px; }
.tip { margin-bottom: 14px; }
.pager { margin-top: 14px; justify-content: flex-end; }
.muted { color: #909399; font-size: 12px; }
</style>
