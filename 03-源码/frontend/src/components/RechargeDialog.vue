<script setup>
import { computed, ref } from 'vue'
import { recharge } from '@/api/member'
import { money } from '@/utils/format'
import { ElMessage } from 'element-plus'

const props = defineProps({ modelValue: Boolean, memberId: { type: Number, required: true } })
const emit = defineEmits(['update:modelValue', 'updated'])
const visible = computed({ get: () => props.modelValue, set: value => emit('update:modelValue', value) })
const amount = ref(500)
const submitting = ref(false)
const pending = ref(null)
const gift = computed(() => amount.value >= 2000 ? 200 : amount.value >= 1000 ? 80 : amount.value >= 500 ? 30 : 0)

async function submit() {
  if (submitting.value || !amount.value) return
  if (!pending.value) {
    const suffix = Array.from(crypto.getRandomValues(new Uint32Array(2)), value => value.toString(16)).join('')
    pending.value = { amount: amount.value, bizNo: `RC-${Date.now()}-${suffix}` }
  }
  submitting.value = true
  try {
    await recharge(props.memberId, pending.value)
    pending.value = null
    visible.value = false
    ElMessage.success('模拟充值成功，已开通超级会员')
    emit('updated')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog v-model="visible" title="储值充值" width="min(420px, 92vw)" :close-on-click-modal="!submitting" :close-on-press-escape="!submitting" :show-close="!submitting">
    <el-form label-width="90px">
      <el-form-item label="充值金额">
        <el-input-number v-model="amount" :disabled="!!pending" :min="0.01" :max="100000" :precision="2" :step="100" style="width:100%" />
      </el-form-item>
    </el-form>
    <p>赠送 ¥{{ money(gift) }}，预计到账 ¥{{ money(Number(amount || 0) + gift) }}</p>
    <p class="hint">课堂演示使用模拟充值。首次成功充值后成为超级会员，新预约享 8.8 折，余额用完仍保留身份。</p>
    <p v-if="pending" class="hint">本笔充值已提交，可使用相同金额和单号重试。</p>
    <template #footer>
      <el-button :disabled="submitting" @click="visible = false">关闭</el-button>
      <el-button type="primary" :loading="submitting" @click="submit">{{ pending ? '重试本笔充值' : '确认模拟充值' }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.hint { font-size: 13px; line-height: 1.7; color: #737b89; }
</style>
