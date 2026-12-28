<script setup>
import { reactive, shallowRef, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { listBookable } from '@/api/barber'
import { rescheduleSlots, rescheduleAppointment } from '@/api/appointment'
import { today, fmtTime, money } from '@/utils/format'

const visible = defineModel({ type: Boolean, required: true })
const props = defineProps({ appointment: { type: Object, default: null } })
const emit = defineEmits(['updated'])
const choice = reactive({ barberId: null, date: '', start: '' })
const barbers = shallowRef([])
const slots = shallowRef([])
const loading = shallowRef(false)
const saving = shallowRef(false)
let request = 0

watch(() => [visible.value, props.appointment], async ([open, appointment], _, onCleanup) => {
  let active = true
  onCleanup(() => { active = false })
  if (!open || !appointment) return
  barbers.value = []
  choice.barberId = appointment.barberId
  choice.date = appointment.appointmentDate
  try {
    const items = await listBookable({ storeId: appointment.storeId })
    if (active) barbers.value = items
  } catch { /* API feedback is shown centrally. */ }
})

watch(() => [visible.value, props.appointment?.id, choice.barberId, choice.date], async ([open, id, barberId, date]) => {
  const generation = ++request
  choice.start = ''
  slots.value = []
  if (!open || !id || !barberId || !date) {
    loading.value = false
    return
  }
  loading.value = true
  try {
    const response = await rescheduleSlots(id, barberId, date)
    if (generation === request) slots.value = response.slots
  } catch { /* API feedback is shown centrally. */ }
  finally { if (generation === request) loading.value = false }
})

function disablePast(date) {
  const now = new Date()
  now.setHours(0, 0, 0, 0)
  return date < now
}

async function submit() {
  if (saving.value || !choice.start) return
  saving.value = true
  try {
    await rescheduleAppointment(props.appointment.id, { ...choice, expectedVersion: props.appointment.version })
    ElMessage.success('改约成功')
    visible.value = false
    emit('updated')
  } catch { /* Keep the dialog open so the user can select another slot. */ }
  finally { saving.value = false }
}
</script>

<template>
  <el-dialog v-model="visible" title="改约" width="min(460px, 94vw)" :close-on-click-modal="!saving">
    <p v-if="appointment">{{ appointment.storeName }} · {{ appointment.serviceName }} · ¥{{ money(appointment.payAmount) }}</p>
    <p>可更换同门店的技师或时间，原订单金额和付款随预约保留。</p>
    <el-form label-position="top" :disabled="saving">
      <el-form-item label="技师">
        <el-select v-model="choice.barberId" placeholder="选择技师">
          <el-option v-for="barber in barbers" :key="barber.id" :label="barber.name" :value="barber.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="新预约日期">
        <el-date-picker v-model="choice.date" type="date" value-format="YYYY-MM-DD" :disabled-date="disablePast" :placeholder="today()" />
      </el-form-item>
      <el-form-item label="新预约时段">
        <el-select v-model="choice.start" :loading="loading" placeholder="选择时段" no-data-text="当前日期暂无时段">
          <el-option v-for="slot in slots" :key="slot.start" :label="fmtTime(slot.start) + '–' + fmtTime(slot.end)" :value="slot.start" />
        </el-select>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="visible = false">关闭</el-button>
      <el-button type="primary" :loading="saving" :disabled="!choice.start || loading" @click="submit">确认改约</el-button>
    </template>
  </el-dialog>
</template>
