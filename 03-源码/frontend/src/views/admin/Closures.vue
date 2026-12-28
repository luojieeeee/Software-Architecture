<script setup>
import { onMounted, reactive, shallowRef, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listBookable } from '@/api/barber'
import { getAppointment, cancelAppointment } from '@/api/appointment'
import { operationStores, listClosures, previewClosure, addClosure, closureImpact, revokeClosure } from '@/api/operations'
import { fmtDateTime } from '@/utils/format'
import RescheduleDialog from '@/components/RescheduleDialog.vue'

const stores = shallowRef([])
const barbers = shallowRef([])
const closures = shallowRef([])
const orders = shallowRef([])
const active = shallowRef(null)
const previewKey = shallowRef('')
const busy = shallowRef(false)
const rescheduleVisible = shallowRef(false)
const rescheduleTarget = shallowRef(null)
const draft = reactive({ storeId: null, barberId: null, startsAt: '', endsAt: '', reason: '' })

async function load() {
  if (!draft.storeId) return
  const storeId = draft.storeId
  const items = await listClosures(storeId)
  if (draft.storeId === storeId) closures.value = items
}

onMounted(async () => {
  try {
    stores.value = await operationStores()
    draft.storeId = stores.value[0]?.id ?? null
  } catch { /* API feedback is shown centrally. */ }
})

watch(() => draft.storeId, async (storeId, _, onCleanup) => {
  let current = true
  onCleanup(() => { current = false })
  draft.barberId = null
  active.value = null
  orders.value = []
  closures.value = []
  barbers.value = []
  if (!storeId) return
  try {
    await load()
    const items = await listBookable({ storeId })
    if (current) barbers.value = items
  } catch { /* API feedback is shown centrally. */ }
})

function key() { return JSON.stringify(draft) }

async function preview() {
  if (busy.value) return
  busy.value = true
  active.value = null
  previewKey.value = ''
  orders.value = []
  try {
    const snapshot = key()
    const impacted = await previewClosure(JSON.parse(snapshot))
    if (snapshot === key()) {
      orders.value = impacted
      previewKey.value = snapshot
    }
  } catch { /* API feedback is shown centrally. */ }
  finally { busy.value = false }
}

async function apply() {
  if (busy.value || previewKey.value !== key()) return
  busy.value = true
  try {
    await ElMessageBox.confirm('确认封锁该时段并向受影响顾客发送站内消息？', '发布临时安排')
    const result = await addClosure(JSON.parse(previewKey.value))
    active.value = result.id
    orders.value = result.impacted
    previewKey.value = ''
    await load()
    ElMessage.success('临时安排已发布')
  } catch { /* API feedback is shown centrally. */ }
  finally { busy.value = false }
}

async function inspect(id = active.value) {
  if (!id) return
  try {
    orders.value = await closureImpact(draft.storeId, id)
    active.value = id
    previewKey.value = ''
  } catch { /* API feedback is shown centrally. */ }
}

async function revoke(row) {
  if (busy.value) return
  busy.value = true
  try {
    await ElMessageBox.confirm('撤销临时安排后，该时段会按排班恢复可约。', '撤销临时安排')
    await revokeClosure(draft.storeId, row.id)
    await load()
    if (active.value === row.id) await inspect(row.id)
  } catch { /* API feedback is shown centrally. */ }
  finally { busy.value = false }
}

async function reschedule(row) {
  try {
    rescheduleTarget.value = await getAppointment(row.id)
    rescheduleVisible.value = true
  } catch { /* API feedback is shown centrally. */ }
}

async function cancel(row) {
  if (busy.value) return
  busy.value = true
  try {
    const { value } = await ElMessageBox.prompt('已支付订单将全额退款，请填写原因。', '取消受影响预约', {
      inputValidator: text => Boolean(text?.trim()) || '请输入取消原因'
    })
    await cancelAppointment(row.id, value)
    await inspect()
  } catch { /* API feedback is shown centrally. */ }
  finally { busy.value = false }
}
</script>

<template>
  <section class="operations">
    <h2>临时停业与请假</h2>
    <el-card>
      <el-form label-position="top" :disabled="busy" @submit.prevent="preview">
        <div class="fields">
          <el-form-item label="门店"><el-select v-model="draft.storeId"><el-option v-for="s in stores" :key="s.id" :value="s.id" :label="s.name" /></el-select></el-form-item>
          <el-form-item label="范围"><el-select v-model="draft.barberId" clearable placeholder="整店停业"><el-option v-for="b in barbers" :key="b.id" :value="b.id" :label="b.name" /></el-select></el-form-item>
          <el-form-item label="开始时间"><el-date-picker v-model="draft.startsAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" /></el-form-item>
          <el-form-item label="结束时间"><el-date-picker v-model="draft.endsAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" /></el-form-item>
        </div>
        <el-form-item label="原因"><el-input v-model.trim="draft.reason" maxlength="160" /></el-form-item>
        <el-button native-type="submit" :disabled="!draft.storeId || !draft.startsAt || !draft.endsAt || !draft.reason">预览受影响预约</el-button>
        <el-button type="primary" :disabled="previewKey !== key()" @click="apply">发布安排并通知</el-button>
      </el-form>
    </el-card>
    <el-card v-if="active || previewKey === key()">
      <h3>受影响预约（{{ orders.length }}）</h3>
      <el-table :data="orders" empty-text="没有待处理的预约">
        <el-table-column prop="number" label="预约单号" min-width="160" />
        <el-table-column prop="barber" label="技师" />
        <el-table-column prop="service" label="项目" />
        <el-table-column label="开始时间" min-width="145"><template #default="{ row }">{{ fmtDateTime(row.startsAt) }}</template></el-table-column>
        <el-table-column v-if="active" label="处理" width="160"><template #default="{ row }">
          <el-button link type="primary" :disabled="row.checkedIn || busy" @click="reschedule(row)">改约</el-button>
          <el-button link type="danger" :disabled="busy" @click="cancel(row)">取消预约</el-button>
        </template></el-table-column>
      </el-table>
    </el-card>
    <el-card>
      <h3>已发布安排</h3>
      <el-table :data="closures">
        <el-table-column label="范围"><template #default="{ row }">{{ row.barberId ? barbers.find(b => b.id === row.barberId)?.name || '技师 ' + row.barberId : '整店' }}</template></el-table-column>
        <el-table-column prop="reason" label="原因" />
        <el-table-column label="开始" min-width="145"><template #default="{ row }">{{ fmtDateTime(row.startsAt) }}</template></el-table-column>
        <el-table-column label="结束" min-width="145"><template #default="{ row }">{{ fmtDateTime(row.endsAt) }}</template></el-table-column>
        <el-table-column label="操作" width="160"><template #default="{ row }">
          <span v-if="row.revokedAt">已撤销</span>
          <template v-else><el-button link @click="inspect(row.id)">查看影响</el-button><el-button link type="danger" :disabled="busy" @click="revoke(row)">撤销</el-button></template>
        </template></el-table-column>
      </el-table>
    </el-card>
    <RescheduleDialog v-model="rescheduleVisible" :appointment="rescheduleTarget" @updated="inspect()" />
  </section>
</template>

<style scoped>
.operations { display: grid; gap: 16px; }
.operations h2, .operations h3 { margin: 0 0 12px; }
.fields { display: grid; gap: 12px; grid-template-columns: repeat(auto-fit, minmax(205px, 1fr)); }
</style>
