<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { listOpenStores } from '@/api/store'
import { listOnSale } from '@/api/service'
import { listBookable } from '@/api/barber'
import { availableSlots, createAppointment } from '@/api/appointment'
import { money, fmtTime, today } from '@/utils/format'
import { ElMessage } from 'element-plus'
import { useRouter, useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { getMember } from '@/api/member'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const member = ref(null)
let ready = false
let barberRequest = 0
let slotRequest = 0
const step = ref(0)
const submitting = ref(false)
const loadingSlots = ref(false)
const slots = ref([])

const stores = ref([])
const services = ref([])
const barbers = ref([])

const sel = reactive({
  storeId: null,
  serviceId: null,
  barberId: null,
  date: today(),
  startTime: '',
  remark: ''
})

const storeName = computed(() => stores.value.find((s) => s.id === sel.storeId)?.name || '—')
const serviceName = computed(() => services.value.find((s) => s.id === sel.serviceId)?.name || '—')
const barberName = computed(() => barbers.value.find((b) => b.id === sel.barberId)?.name || '—')
const selectedService = computed(() => services.value.find((service) => service.id === sel.serviceId))
const estimatedAmount = computed(() => Number(selectedService.value?.price || 0) * Number(member.value?.discountRate || 1))

const canNext = computed(() => {
  if (step.value === 0) return !!sel.storeId
  if (step.value === 1) return sel.serviceId && sel.barberId && sel.date
  if (step.value === 2) return slots.value.length > 0 && !!sel.startTime
  return true
})

function disablePast(date) {
  return date < new Date(new Date().toDateString())
}

async function loadBase() {
  const result = await Promise.all([listOpenStores(), listOnSale(), getMember(auth.user.memberId)])
  stores.value = result[0]
  services.value = result[1]
  member.value = result[2]
  ready = true
  await applyPreset()
}
async function onStoreChange() {
  const request = ++barberRequest
  const storeId = sel.storeId
  sel.barberId = null
  barbers.value = []
  invalidateSlots()
  const result = await listBookable({ storeId, serviceId: sel.serviceId || 0 })
  if (request !== barberRequest) return false
  barbers.value = result
  return true
}
async function applyPreset() {
  if (!ready) return
  const storeId = Number(route.query.storeId)
  const barberId = Number(route.query.barberId)
  if (!storeId || !stores.value.some(store => store.id === storeId)) return
  sel.storeId = storeId
  if (!await onStoreChange()) return
  if (barberId) {
    const selected = barbers.value.find(barber => barber.id === barberId && barber.bookable)
    if (selected) sel.barberId = selected.id
    else ElMessage.info('该技师当前不可预约，请重新选择')
  }
  step.value = 1
}
function invalidateSlots() {
  slotRequest++
  sel.startTime = ''
  slots.value = []
  loadingSlots.value = false
}
async function onServiceChange() {
  const barberId = sel.barberId
  if (await onStoreChange() && barbers.value.some(barber => barber.id === barberId && barber.bookable)) {
    sel.barberId = barberId
  }
}
async function onDateChange() {
  invalidateSlots()
  await fetchSlots()
}
async function fetchSlots() {
  invalidateSlots()
  if (!sel.storeId || !sel.barberId || !sel.serviceId || !sel.date) return
  const request = slotRequest
  loadingSlots.value = true
  try {
    const res = await availableSlots({
      storeId: sel.storeId,
      barberId: sel.barberId,
      serviceId: sel.serviceId,
      date: sel.date
    })
    if (request === slotRequest) slots.value = res.slots || []
  } catch {
    if (request === slotRequest) slots.value = []
  } finally {
    if (request === slotRequest) loadingSlots.value = false
  }
}

function next() {
  if (step.value === 1) {
    fetchSlots()
  }
  step.value++
}

async function submit() {
  if (submitting.value) return
  submitting.value = true
  try {
    const res = await createAppointment({
      storeId: sel.storeId,
      barberId: sel.barberId,
      serviceId: sel.serviceId,
      appointmentDate: sel.date,
      startTime: sel.startTime,
      remark: sel.remark
    })
    ElMessage.success(`预约成功！单号 ${res.appointmentNo}`)
    // 重置并跳转到「我的预约」，让顾客立即看到这条预约及其状态
    step.value = 0
    sel.startTime = ''
    sel.remark = ''
    slots.value = []
    router.push('/customer/my')
  } catch {
    // 拦截器已提示（含超卖 1001 等）
  } finally {
    submitting.value = false
  }
}

onMounted(loadBase)
watch(() => [route.query.storeId, route.query.barberId], applyPreset)
</script>

<template>
  <div>
    <h2 class="page-title">预约理发</h2>
    <el-card>
      <el-steps :active="step" align-center finish-status="success" class="steps">
        <el-step title="选门店" />
        <el-step title="选项目与技师" />
        <el-step title="选时段" />
        <el-step title="确认提交" />
      </el-steps>

      <!-- Step 1: 门店 -->
      <div v-show="step === 0">
        <el-radio-group v-model="sel.storeId" class="pick-group" @change="onStoreChange">
          <el-radio-button v-for="s in stores" :key="s.id" :value="s.id">
            {{ s.name }}
          </el-radio-button>
        </el-radio-group>
      </div>

      <!-- Step 2: 项目 + 技师 + 日期 -->
      <div v-show="step === 1">
        <div class="field-label">服务项目</div>
        <el-radio-group v-model="sel.serviceId" class="pick-group" @change="onServiceChange">
          <el-radio-button v-for="sv in services" :key="sv.id" :value="sv.id">
            {{ sv.name }} ¥{{ money(sv.price) }}/{{ sv.durationMinutes }}分
          </el-radio-button>
        </el-radio-group>

        <div class="field-label">技师</div>
        <el-radio-group v-model="sel.barberId" class="pick-group" @change="invalidateSlots">
          <el-radio-button v-for="b in barbers" :key="b.id" :value="b.id" :disabled="!b.bookable">
            {{ b.name }}（{{ b.levelLabel }}）
          </el-radio-button>
        </el-radio-group>

        <div class="field-label">预约日期</div>
        <el-date-picker
          v-model="sel.date"
          type="date"
          :disabled-date="disablePast"
          value-format="YYYY-MM-DD"
          placeholder="选择日期"
          @change="onDateChange"
        />
      </div>

      <!-- Step 3: 时段 -->
      <div v-show="step === 2">
        <div v-if="loadingSlots" v-loading="true" style="height: 120px;" />
        <el-empty v-else-if="!slots.length" description="该条件下暂无可约时段，请调整技师或日期" />
        <div v-else>
          <el-alert
            :title="`共 ${slots.length} 个可约时段`"
            type="info" :closable="false" style="margin-bottom: 12px;"
          />
          <el-radio-group v-model="sel.startTime" class="slot-group">
            <el-radio-button v-for="(sl, i) in slots" :key="i" :value="fmtTime(sl.start)">
              {{ fmtTime(sl.start) }} - {{ fmtTime(sl.end) }}
            </el-radio-button>
          </el-radio-group>
        </div>
        <div class="field-label">备注（选填）</div>
        <el-input v-model="sel.remark" placeholder="如：想换个发型，参考图已发" maxlength="100" />
      </div>

      <!-- Step 4: 确认 -->
      <div v-show="step === 3">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="门店">{{ storeName }}</el-descriptions-item>
          <el-descriptions-item label="服务项目">{{ serviceName }}</el-descriptions-item>
          <el-descriptions-item label="技师">{{ barberName }}</el-descriptions-item>
          <el-descriptions-item label="日期">{{ sel.date }}</el-descriptions-item>
          <el-descriptions-item label="时段">{{ sel.startTime }}</el-descriptions-item>
          <el-descriptions-item label="项目原价">¥{{ money(selectedService?.price) }}</el-descriptions-item>
          <el-descriptions-item label="会员优惠">{{ Number(member?.discountRate) < 1 ? '超级会员 8.8 折' : '普通会员原价' }}</el-descriptions-item>
          <el-descriptions-item label="预估应付">¥{{ money(estimatedAmount) }}，以提交后的预约金额为准</el-descriptions-item>
          <el-descriptions-item label="备注">{{ sel.remark || '—' }}</el-descriptions-item>
        </el-descriptions>
      </div>

      <div class="actions">
        <el-button v-if="step > 0" @click="step--">上一步</el-button>
        <el-button v-if="step < 3" type="primary" :disabled="!canNext" @click="next">下一步</el-button>
        <el-button v-if="step === 3" type="success" :loading="submitting" @click="submit">确认预约</el-button>
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.steps { margin-bottom: 24px; }
.field-label { font-weight: 600; margin: 16px 0 8px; color: #303133; }
.pick-group { display: flex; flex-wrap: wrap; gap: 10px; }
.slot-group { display: flex; flex-wrap: wrap; gap: 10px; }
.actions { margin-top: 24px; text-align: right; }
</style>
