<script setup>
import { ref, reactive, computed } from 'vue'
import { pageAppointments, confirmAppointment, checkinAppointment, markNoShow, cancelAppointment } from '@/api/appointment'
import { APPT_STATUS, PAYMENT_STATUS } from '@/config'
import PaymentDialog from '@/components/PaymentDialog.vue'
import { useAuthStore } from '@/stores/auth'
import { getPaymentByAppointment, refundOrder } from '@/api/payment'
import { usePolling } from '@/composables/usePolling'
import { money, fmtDate, fmtTime } from '@/utils/format'
import { Search, Refresh } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'

const loading = ref(false)
const rows = ref([])
const total = ref(0)
const auth = useAuthStore()
const canCollect = computed(() => ['ADMIN', 'MANAGER'].includes(auth.user?.role))
const paymentVisible = ref(false)
const paymentTarget = ref(null)
let generation = 0

function openPayment(row) {
  paymentTarget.value = row
  paymentVisible.value = true
}
async function refund(row) {
  try {
    await ElMessageBox.confirm('确认全额退款并冲销消费及积分？到店付款须先完成实际退费。', '全额退款', { type: 'warning', confirmButtonText: '确认已办理退款' })
    const payment = await getPaymentByAppointment(row.id)
    await refundOrder(payment.id)
    ElMessage.success('已退款')
    await search()
  } catch {
    // Cancellation and request errors leave the current list available.
  }
}
const q = reactive({ keyword: '', status: null, storeId: '', current: 1, size: 10 })

const period = ref('current')
const statusMap = computed(() => Object.fromEntries(
  Object.entries(APPT_STATUS).filter(([status]) => [3, 4, 5].includes(Number(status)) === (period.value === 'history'))
))
function changePeriod() {
  q.current = 1
  q.status = null
  search()
}
function labelOf(s) { return APPT_STATUS[s]?.label || s }
function tagOf(s) { return APPT_STATUS[s]?.type || 'info' }

async function search(silent = false) {
  const request = ++generation
  const quiet = silent === true
  if (!quiet) loading.value = true
  try {
    const params = { current: q.current, size: q.size, history: period.value === "history" }
    if (q.keyword) params.keyword = q.keyword
    if (q.status != null) params.status = q.status
    if (q.storeId) params.storeId = q.storeId
    const res = await pageAppointments(params, quiet)
    if (request !== generation) return
    rows.value = res.records || []
    total.value = res.total || 0
    const lastPage = Math.max(1, Math.ceil(total.value / q.size))
    if (q.current > lastPage) {
      q.current = lastPage
      return search(quiet)
    }
  } finally {
    if (request === generation) loading.value = false
  }
}
function reset() {
  q.keyword = ''; q.status = null; q.storeId = ''; q.current = 1
  search()
}

async function act(row, type) {
  try {
    if (type === 'cancel') {
      const { value } = await ElMessageBox.prompt('取消原因', '取消预约', {
        confirmButtonText: '确定', inputType: 'textarea',
        inputValidator: (v) => (v && v.trim()) ? true : '请填写原因'
      })
      await cancelAppointment(row.id, value)
    } else if (type === 'confirm') await confirmAppointment(row.id)
    else if (type === 'checkin') {
      const ticket = await checkinAppointment(row.id)
      ElMessage.info(ticket.status >= 4 ? '该预约的排队已结束' : '票号 ' + ticket.ticketNo + ' · 请在排队叫号页操作')
      return
    }
    else if (type === 'noshow') await markNoShow(row.id)
    ElMessage.success('操作成功')
    search()
  } catch (e) {
    if (e !== 'cancel') { /* 拦截器已提示业务错误 */ }
  }
}

usePolling(() => search(true), 5000)
</script>

<template>
  <div>
    <h2 class="page-title">预约管理</h2>
    <el-tabs v-model="period" @tab-change="changePeriod">
      <el-tab-pane label="当前预约" name="current" />
      <el-tab-pane label="历史预约" name="history" />
    </el-tabs>
    <el-card>
      <el-form :inline="true" class="filters">
        <el-form-item label="单号/关键字">
          <el-input v-model="q.keyword" placeholder="预约单号" clearable @keyup.enter="search" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="q.status" placeholder="全部" clearable style="width:140px;">
            <el-option v-for="(v, k) in statusMap" :key="k" :label="v.label" :value="Number(k)" />
          </el-select>
        </el-form-item>
        <el-form-item label="门店">
          <el-input v-model="q.storeId" placeholder="门店ID" clearable style="width:110px;" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="search">查询</el-button>
          <el-button :icon="Refresh" @click="reset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-table :data="rows" v-loading="loading" empty-text="暂无预约">
        <el-table-column prop="appointmentNo" label="单号" width="170" />
        <el-table-column label="门店/技师" width="130">
          <template #default="{ row }">{{ row.storeName }} / {{ row.barberName }}<div class="muted">{{ row.serviceName }}</div></template>
        </el-table-column>
        <el-table-column label="会员" width="90" prop="memberId" />
        <el-table-column prop="remark" label="顾客备注" min-width="110" show-overflow-tooltip />
        <el-table-column label="日期/时间" width="160">
          <template #default="{ row }">{{ fmtDate(row.appointmentDate) }} {{ fmtTime(row.startTime) }}</template>
        </el-table-column>
        <el-table-column label="付款" min-width="150">
          <template #default="{ row }">
            <div>应付 ¥{{ money(row.payAmount) }}</div>
            <div class="muted">实收 ¥{{ money(row.paidAmount) }} · {{ PAYMENT_STATUS[row.paymentStatus] }}</div>
            <div v-if="Number(row.discountRate) < 1" class="muted">原价 ¥{{ money(row.originalAmount) }} · 8.8 折</div>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><el-tag :type="tagOf(row.status)">{{ labelOf(row.status) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" min-width="280">
          <template #default="{ row }">
            <el-button v-if="row.status === 0" size="small" type="primary" @click="act(row, 'confirm')">确认</el-button>
            <el-button v-if="row.status === 1" size="small" type="warning" @click="act(row, 'checkin')">到店签到</el-button>
            <router-link v-if="row.status === 2" to="/admin/queue">查看叫号</router-link>
            <el-button v-if="row.status === 0 || row.status === 1" size="small" type="danger" @click="act(row, 'noshow')">标记爽约</el-button>
            <el-button v-if="auth.hasPerm('appointment:cancel') && [0, 1].includes(row.status)" size="small" text type="danger" @click="act(row, 'cancel')">取消</el-button>
            <el-button v-if="canCollect && [0, 1, 2, 6].includes(row.status) && [1, 5].includes(row.paymentStatus)" size="small" type="success" @click="openPayment(row)">确认到店收款</el-button>
            <el-button v-if="canCollect && row.status === 3 && row.paymentStatus === 2" size="small" type="danger" plain @click="refund(row)">全额退款</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        class="pager"
        v-model:current-page="q.current"
        :page-size="q.size"
        :total="total"
        layout="total, prev, pager, next"
        @current-change="search"
      />
    </el-card>
    <PaymentDialog v-model="paymentVisible" :appointment="paymentTarget" management @updated="search()" />
  </div>
</template>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.filters { margin-bottom: 12px; }
.pager { margin-top: 16px; justify-content: flex-end; }
.muted { color: #909399; font-size: 12px; }
</style>
