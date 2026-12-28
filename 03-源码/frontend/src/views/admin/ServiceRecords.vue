<script setup>
import { ref, watch } from 'vue'
import { serviceRecords } from '@/api/queue'
import http from '@/api/http'
import { getAppointment } from '@/api/appointment'
import { getPaymentByAppointment, refundOrder } from '@/api/payment'
import PaymentDialog from '@/components/PaymentDialog.vue'
import { useAuthStore } from '@/stores/auth'
import { ElMessage, ElMessageBox } from 'element-plus'
import { usePolling } from '@/composables/usePolling'
import { today, fmtDateTime, money } from '@/utils/format'
import { APPT_STATUS, PAYMENT_STATUS } from '@/config'

const auth = useAuthStore()
const paymentVisible = ref(false)
const paymentTarget = ref(null)
const busy = ref(false)
const receiptVisible = ref(false)
const receiptLink = ref('')

async function collect(row) {
  if (busy.value) return
  busy.value = true
  try {
    let id = row.appointmentId
    if (!id) {
      await ElMessageBox.confirm('按该服务原价快照补建待支付订单，请核对历史是否已线下收款。', '补建历史结算')
      const order = await http.post(`/api/v1/appointments/walk-in/${row.ticketId}/settlement`)
      id = order.id
    }
    paymentTarget.value = await getAppointment(id)
    paymentVisible.value = true
  } catch {
    // 请求错误由拦截器提示，取消确认时结束本次操作。
  } finally {
    busy.value = false
  }
}
async function refund(row) {
  if (busy.value) return
  busy.value = true
  try {
    await ElMessageBox.confirm('确认已核实退款，并按原付款方式全额退回？', '退款确认')
    const payment = await getPaymentByAppointment(row.appointmentId)
    await refundOrder(payment.id)
    ElMessage.success('退款已记录')
    await load()
  } catch {
    // 请求错误由拦截器提示，取消确认时结束本次操作。
  } finally {
    busy.value = false
  }
}
function receipt(row) {
  const base = `${location.origin}${location.pathname}`
  receiptLink.value = `${base}#/walk-in-review/${row.reviewToken}`
  receiptVisible.value = true
}

const date = ref(today())
const records = ref([])
const loading = ref(false)
let generation = 0

function disableFuture(value) {
  return value > new Date(`${today()}T23:59:59`)
}
async function load(silent = false) {
  if (!date.value) return
  const request = ++generation
  if (!silent) loading.value = true
  try {
    const result = await serviceRecords({ date: date.value }, silent)
    if (request === generation) records.value = result
  } finally {
    if (request === generation) loading.value = false
  }
}
watch(date, () => {
  records.value = []
  load()
})
usePolling(() => load(true), 3000)
</script>

<template>
  <div>
    <h2 class="page-title">服务记录</h2>
    <el-card>
      <div class="filters">
        <el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" :disabled-date="disableFuture" :clearable="false" />
        <el-button @click="load()">刷新</el-button>
        <span>共 {{ records.length }} 次服务</span>
      </div>
      <el-table :data="records" v-loading="loading" empty-text="当日暂无服务记录">
        <el-table-column label="顾客" min-width="160"><template #default="{ row }">{{ row.memberNo || '到店顾客' }}<div class="muted">{{ row.phoneMasked }}</div></template></el-table-column>
        <el-table-column label="门店 / 技师" min-width="170"><template #default="{ row }">{{ row.storeName }}<div>{{ row.barberName }}</div></template></el-table-column>
        <el-table-column prop="serviceName" label="服务项目" min-width="130" />
        <el-table-column label="服务时间" min-width="180"><template #default="{ row }">{{ fmtDateTime(row.startedAt) }}<div>{{ row.finishedAt ? fmtDateTime(row.finishedAt) : '服务中' }}</div></template></el-table-column>
        <el-table-column label="预约 / 付款" min-width="160"><template #default="{ row }">
          <template v-if="row.appointmentId"><div>{{ APPT_STATUS[row.appointmentStatus]?.label }}</div><div>{{ PAYMENT_STATUS[row.paymentStatus] }} · 应付 ¥{{ money(row.payAmount) }}</div></template>
          <span v-else>历史现场服务，待核对结算</span>
        </template></el-table-column>
        <el-table-column label="顾客评价" min-width="190"><template #default="{ row }"><template v-if="row.reviewScore"><el-rate :model-value="row.reviewScore" disabled /><div>{{ row.reviewContent || '已评分' }}</div></template><span v-else class="muted">未评价（自愿）</span></template></el-table-column>
        <el-table-column label="操作" min-width="220"><template #default="{ row }">
          <el-button v-if="auth.hasPerm('payment:pay') && (!row.appointmentId || [1,5].includes(row.paymentStatus))" :disabled="busy" size="small" type="primary" @click="collect(row)">{{ row.appointmentId ? '收款' : '补建结算' }}</el-button>
          <el-button v-if="auth.hasPerm('payment:refund') && row.paymentStatus === 2 && row.finishedAt" :disabled="busy" size="small" @click="refund(row)">退款</el-button>
          <el-button v-if="row.reviewToken && row.paymentStatus === 2 && row.finishedAt && !row.reviewScore" size="small" @click="receipt(row)">顾客评价链接</el-button>
        </template></el-table-column>
      </el-table>
    </el-card>
    <PaymentDialog v-model="paymentVisible" :appointment="paymentTarget" management @updated="load()" />
    <el-dialog v-model="receiptVisible" title="顾客自愿评价" width="min(560px, 92vw)">
      <p>将链接交给本次服务顾客，顾客可自行选择是否评价。</p>
      <el-input :model-value="receiptLink" readonly />
      <a :href="receiptLink" target="_blank" rel="noopener">打开评价页面</a>
    </el-dialog>
  </div>
</template>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.filters { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; margin-bottom: 16px; }
.muted { color: #737b89; font-size: 12px; }
</style>
