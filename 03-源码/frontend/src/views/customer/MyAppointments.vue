<script setup>
import { ref, reactive, inject, shallowRef } from 'vue'
import RescheduleDialog from '@/components/RescheduleDialog.vue'
import { useRouter } from 'vue-router'
import { pageAppointments, cancelAppointment, checkinAppointment } from '@/api/appointment'
import { usePolling } from '@/composables/usePolling'
import PaymentDialog from '@/components/PaymentDialog.vue'
import { createReview } from '@/api/review'
import { money, fmtDate, fmtTime } from '@/utils/format'
import { APPT_STATUS, PAYMENT_STATUS } from '@/config'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const list = ref([])
const loading = ref(false)

function apptLabel(s) { return APPT_STATUS[s]?.label || s }
function apptTag(s) { return APPT_STATUS[s]?.type || 'info' }

const router = useRouter()
const { refreshTicket } = inject('customerQueue')
const period = ref('current')
const page = ref(1)
const pageSize = 10
const total = ref(0)
const checkingId = ref(null)
const rescheduleVisible = shallowRef(false)
const rescheduleTarget = shallowRef(null)
function openReschedule(row) {
  rescheduleTarget.value = row
  rescheduleVisible.value = true
}
function canReschedule(row) {
  return row.orderSource === 0 && [0, 1].includes(row.status) && !row.checkedIn
}
let queryId = 0

async function load(silent = false) {
  if (!auth.user?.memberId) return
  const id = ++queryId
  if (!silent) loading.value = true
  try {
    const result = await pageAppointments({
      history: period.value === 'history', current: page.value, size: pageSize
    }, silent)
    if (id !== queryId) return
    total.value = result.total
    const lastPage = Math.max(1, Math.ceil(result.total / pageSize))
    if (page.value > lastPage) {
      page.value = lastPage
      return load(silent)
    }
    list.value = result.records
  } finally {
    if (id === queryId) loading.value = false
  }
}

function changePeriod() {
  page.value = 1
  list.value = []
  load()
}

async function checkIn(row) {
  checkingId.value = row.id
  try {
    const ticket = await checkinAppointment(row.id)
    if (ticket.status >= 4) {
      ElMessage.info('该预约的排队已结束')
      return
    }
    ElMessage.success('签到成功 · ' + ticket.ticketNo)
    await refreshTicket()
    await router.push('/customer/queue')
  } finally {
    checkingId.value = null
  }
}

const paymentVisible = ref(false)
const paymentTarget = ref(null)
function canPay(row) {
  return [0, 1, 2, 6].includes(row.status) && [1, 5].includes(row.paymentStatus)
}
function doPay(row) {
  paymentTarget.value = row
  paymentVisible.value = true
}

// ---------- 评价 ----------
const reviewVisible = ref(false)
const submitting = ref(false)
const reviewTarget = ref(null)
const reviewForm = reactive({ appointmentId: null, score: 5, content: '' })

function openReview(row) {
  reviewTarget.value = row
  reviewForm.appointmentId = row.id
  reviewForm.score = 5
  reviewForm.content = ''
  reviewVisible.value = true
}

async function submitReview() {
  submitting.value = true
  try {
    await createReview({
      appointmentId: reviewForm.appointmentId,
      score: reviewForm.score,
      content: reviewForm.content
    })
    ElMessage.success('评价已提交，感谢你的反馈')
    reviewVisible.value = false
    load()
  } catch (e) {
    /* 错误已由拦截器提示（如「该预约已评价」） */
  } finally {
    submitting.value = false
  }
}

// ---------- 取消 ----------
async function cancel(row) {
  try {
    const { value } = await ElMessageBox.prompt('请填写取消原因', '确认取消预约', {
      confirmButtonText: '确定取消',
      cancelButtonText: '再想想',
      inputType: 'textarea',
      inputValidator: (v) => (v && v.trim()) ? true : '请填写取消原因',
      inputPlaceholder: '如：临时有事去不了'
    })
    await cancelAppointment(row.id, value)
    ElMessage.success('已取消')
    load()
  } catch (e) {
    if (e !== 'cancel') { /* 用户取消或已关闭，忽略 */ }
  }
}

usePolling(() => load(true), 5000)
</script>

<template>
  <div>
    <h2 class="page-title">我的订单</h2>
    <p class="muted">预约和已关联会员的现场服务均在此付款与自愿评价。到店付款预约超过签到时限会自动释放。</p>
    <el-tabs v-model="period" @tab-change="changePeriod">
      <el-tab-pane label="当前预约" name="current" />
      <el-tab-pane label="历史预约" name="history" />
    </el-tabs>
    <!-- 桌面端：表格 -->
    <div class="appt-table">
      <el-card>
        <el-table :data="list" v-loading="loading" empty-text="暂无预约">
          <el-table-column prop="appointmentNo" label="预约单号" width="160" />
          <el-table-column label="门店/技师/项目">
            <template #default="{ row }">
              <div>{{ row.storeName }} · {{ row.barberName }}</div><div v-if="row.orderSource === 1" class="muted">现场服务</div>
              <div class="muted">{{ row.serviceName }}</div>
            </template>
          </el-table-column>
          <el-table-column label="日期/时间" width="160">
            <template #default="{ row }">
              {{ fmtDate(row.appointmentDate) }}<br />
              <span class="muted">{{ fmtTime(row.startTime) }} - {{ fmtTime(row.endTime) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="付款" min-width="145">
            <template #default="{ row }">
              <div>应付 ¥{{ money(row.payAmount) }}</div>
              <div class="muted">实收 ¥{{ money(row.paidAmount) }} · {{ PAYMENT_STATUS[row.paymentStatus] }}</div>
              <div v-if="Number(row.discountRate) < 1" class="muted">原价 ¥{{ money(row.originalAmount) }} · 8.8 折</div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="110">
            <template #default="{ row }">
              <el-tag :type="apptTag(row.status)" effect="dark">{{ apptLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="230">
            <template #default="{ row }">
              <el-button v-if="canReschedule(row)" size="small" text @click="openReschedule(row)">改约</el-button>
              <el-button v-if="row.status === 1" type="success" size="small" text
                :loading="checkingId === row.id" @click="checkIn(row)">到店签到</el-button>
              <el-button
                v-if="canPay(row)"
                type="primary" size="small" text
                @click="doPay(row)"
              >支付</el-button>
              <el-button
                v-if="row.status === 3 && !row.reviewed"
                type="success" size="small" text
                @click="openReview(row)"
              >评价</el-button>
              <el-button
                v-if="row.status === 0 || row.status === 1"
                type="danger" size="small" text
                @click="cancel(row)"
              >取消</el-button>
              <span v-if="row.reviewed" class="muted">已评价</span>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </div>

    <!-- 移动端：卡片列表（操作按钮直接可见，避免窄屏表格被截） -->
    <div class="appt-cards">
      <el-empty v-if="!list.length" description="暂无预约" />
      <div v-for="it in list" :key="it.id" class="appt-card">
        <div class="appt-card-head">
          <span class="appt-no">#{{ it.appointmentNo }}</span>
          <el-tag :type="apptTag(it.status)" effect="dark" size="small">{{ apptLabel(it.status) }}</el-tag>
        </div>
        <div class="appt-card-body">
          <div>{{ it.storeName }} · {{ it.barberName }}</div><div v-if="it.orderSource === 1" class="muted">现场服务</div>
          <div class="muted">{{ it.serviceName }}</div>
          <div>{{ fmtDate(it.appointmentDate) }} {{ fmtTime(it.startTime) }}–{{ fmtTime(it.endTime) }}</div>
          <div class="appt-amt">应付 <b>¥{{ money(it.payAmount) }}</b></div>
          <div class="muted">实收 ¥{{ money(it.paidAmount) }} · {{ PAYMENT_STATUS[it.paymentStatus] }}</div>
          <div v-if="Number(it.discountRate) < 1" class="muted">原价 ¥{{ money(it.originalAmount) }} · 超级会员 8.8 折</div>
        </div>
        <div class="appt-card-actions">
          <el-button v-if="canReschedule(it)" size="small" @click="openReschedule(it)">改约</el-button>
          <el-button v-if="it.status === 1" type="success" size="small" :loading="checkingId === it.id"
            @click="checkIn(it)">到店签到</el-button>
          <el-button v-if="canPay(it)" type="primary" size="small" @click="doPay(it)">支付</el-button>
          <el-button v-if="it.status === 3 && !it.reviewed" type="success" size="small" @click="openReview(it)">评价</el-button>
          <el-button v-if="it.status === 0 || it.status === 1" type="danger" size="small" plain @click="cancel(it)">取消</el-button>
          <span v-if="it.reviewed" class="muted">已评价</span>
        </div>
      </div>
    </div>

    <el-pagination v-if="total > pageSize" class="pager" v-model:current-page="page"
      :page-size="pageSize" :total="total" layout="prev, pager, next" @current-change="load()" />

    <RescheduleDialog v-model="rescheduleVisible" :appointment="rescheduleTarget" @updated="load()" />
    <PaymentDialog v-model="paymentVisible" :appointment="paymentTarget" @updated="load()" />

    <!-- 评价弹窗 -->
    <el-dialog v-model="reviewVisible" title="服务评价" :width="'min(420px, 92vw)'">
      <div v-if="reviewTarget" class="review-target muted">
        {{ reviewTarget.storeName }} · {{ reviewTarget.barberName }}
      </div>
      <el-form label-width="60px" style="margin-top:12px;">
        <el-form-item label="评分">
          <el-rate v-model="reviewForm.score" :max="5" show-score />
        </el-form-item>
        <el-form-item label="内容">
          <el-input
            v-model="reviewForm.content"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="说说你的体验（选填）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitReview">提交评价</el-button>
      </template>
    </el-dialog>
  </div>
</template>



<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.muted { color: #909399; font-size: 12px; }
.review-target { margin-bottom: 4px; }

/* 移动端卡片列表（默认隐藏，≤768px 才显示） */
.appt-cards { display: none; }
.appt-card { background: #fff; border: 1px solid #ebeef5; border-radius: 10px; padding: 12px; margin-bottom: 12px; }
.appt-card-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.appt-no { font-weight: 700; color: #1a365d; font-size: 13px; }
.appt-card-body { font-size: 13px; line-height: 1.9; color: #303133; }
.appt-amt { color: #f56c6c; }
.pager { margin-top: 16px; justify-content: flex-end; }
.appt-card-actions :deep(.el-button + .el-button) { margin-left: 0; }
.appt-card-actions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }
@media (max-width: 768px) {
  .appt-table { display: none; }
  .appt-cards { display: block; }
}
</style>
