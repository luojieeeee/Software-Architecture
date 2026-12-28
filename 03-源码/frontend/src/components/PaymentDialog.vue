<script setup>
import { computed, ref, watch } from 'vue'
import { getPaymentByAppointment, payOrder } from '@/api/payment'
import { getMember } from '@/api/member'
import { PAY_TYPES, PAYMENT_STATUS } from '@/config'
import { money } from '@/utils/format'
import { ElMessage } from 'element-plus'

const props = defineProps({
  modelValue: Boolean,
  appointment: { type: Object, default: null },
  management: Boolean
})
const emit = defineEmits(['update:modelValue', 'updated'])
const visible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})
const payment = ref(null)
const balance = ref(null)
const selected = ref(2)
const loading = ref(false)
const submitting = ref(false)
let generation = 0
const payable = computed(() => [1, 5].includes(payment.value?.status))
const choices = computed(() => payment.value?.availablePayTypes || [])
const insufficient = computed(() => selected.value === 1 && Number(balance.value) < Number(payment.value?.amount))
const actionLabel = computed(() => {
  if (props.management) return '确认已收到款项'
  if (selected.value === 3) return '选择到店付款'
  return '确认支付'
})

watch(() => [props.modelValue, props.appointment?.id], async ([open, appointmentId]) => {
  const request = ++generation
  payment.value = null
  balance.value = null
  if (!open || !appointmentId) return
  loading.value = true
  try {
    const result = await getPaymentByAppointment(appointmentId)
    if (request !== generation) return
    payment.value = result
    selected.value = 2
    if (result.availablePayTypes.includes(result.payType)) selected.value = result.payType
    if (props.management) selected.value = 3
    if (!props.management) {
      const member = await getMember(props.appointment.memberId)
      if (request === generation) balance.value = member.balance
    }
  } catch {
    if (request === generation) visible.value = false
  } finally {
    if (request === generation) loading.value = false
  }
})

async function submit() {
  if (submitting.value || !payable.value) return
  submitting.value = true
  try {
    const result = await payOrder(payment.value.id, selected.value)
    payment.value = result
    if (result.status === 5) {
      ElMessage.error('支付未成功，请重试')
      return
    }
    ElMessage.success(result.status === 2 ? '付款成功' : '已选择到店付款，请到店后由店长确认收款')
    emit('updated')
    visible.value = false
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog v-model="visible" :title="management ? '门店收款' : '订单付款'" width="min(440px, 92vw)" :close-on-click-modal="!submitting" :close-on-press-escape="!submitting" :show-close="!submitting">
    <div v-loading="loading" class="payment-body">
      <template v-if="payment">
        <p>{{ appointment.serviceName }} · {{ appointment.storeName }}</p>
        <p>应付 <strong>¥{{ money(payment.amount) }}</strong></p>
        <p v-if="Number(appointment.discountRate) < 1" class="muted">原价 ¥{{ money(appointment.originalAmount) }} · 超级会员 8.8 折</p>
        <p>{{ PAYMENT_STATUS[payment.status] }}</p>
        <el-radio-group v-if="payable" v-model="selected" :disabled="submitting" class="methods">
          <el-radio v-for="type in choices" :key="type" :value="type">{{ PAY_TYPES[type] }}</el-radio>
        </el-radio-group>
        <p v-if="selected === 1 && balance !== null">可用余额 ¥{{ money(balance) }}</p>
        <el-alert v-if="insufficient" title="余额不足，请充值或选择其他付款方式" type="warning" :closable="false" />
        <el-alert v-if="payable && selected === 3" :title="management ? '请核实顾客已实际付款后确认收款。' : '到店付款由店长确认收款后入账，预约开始后 30 分钟仍未签到将释放时段。'" type="info" :closable="false" />
        <p v-if="payable && selected === 2" class="muted">课堂演示使用模拟在线支付。</p>
      </template>
    </div>
    <template #footer>
      <el-button :disabled="submitting" @click="visible = false">关闭</el-button>
      <el-button v-if="payable" type="primary" :loading="submitting" :disabled="loading || insufficient" @click="submit">{{ actionLabel }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.payment-body { min-height: 120px; }
.payment-body strong { font-size: 24px; color: #2b6cb0; }
.methods { display: flex; flex-direction: column; align-items: flex-start; margin-bottom: 12px; }
.muted { color: #737b89; font-size: 13px; }
</style>
