<script setup>
import { computed, onUnmounted, shallowRef, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { sendPhoneCode } from '@/api/verification'

const props = defineProps({
  phone: { type: String, required: true },
  purpose: { type: String, required: true },
  prepare: { type: Function, default: () => true }
})
const proof = defineModel({ type: Object, default: null })
const pending = shallowRef(false)
const challenge = shallowRef(null)
const code = shallowRef('')
const seconds = shallowRef(0)
const eligible = computed(() => /^1[3-9][0-9]{9}$/.test(props.phone))
let timer

watch(() => props.phone, () => {
  challenge.value = null
  code.value = ''
  proof.value = null
  seconds.value = 0
  clearInterval(timer)
})
watch(code, value => {
  proof.value = challenge.value && /^[0-9]{6}$/.test(value)
    ? { phone: props.phone, challengeId: challenge.value.challengeId, code: value } : null
})
onUnmounted(() => clearInterval(timer))

async function send() {
  if (pending.value || seconds.value || !eligible.value || !props.prepare()) return
  const phone = props.phone
  pending.value = true
  try {
    const response = await sendPhoneCode(phone, props.purpose)
    if (props.phone !== phone) return
    challenge.value = response
    code.value = ''
    seconds.value = 60
    clearInterval(timer)
    timer = setInterval(() => {
      seconds.value--
      if (!seconds.value) clearInterval(timer)
    }, 1000)
    ElMessage.success(response.demo ? '请求已提交，请联系演示管理员取码' : '请求已提交，请查看短信')
  } catch { /* API feedback is shown centrally. */ }
  finally { pending.value = false }
}
</script>

<template>
  <el-form-item label="手机验证码">
    <el-input v-model="code" maxlength="6" inputmode="numeric" autocomplete="one-time-code" :disabled="!challenge" placeholder="6 位验证码">
      <template #append>
        <el-button :disabled="!eligible || seconds > 0" :loading="pending" @click="send">{{ seconds ? seconds + ' 秒' : '获取验证码' }}</el-button>
      </template>
    </el-input>
    <div v-if="challenge?.demo" class="delivery">
      将下列请求编号交给演示管理员获取验证码
      <el-input :model-value="challenge.challengeId" readonly />
    </div>
  </el-form-item>
</template>

<style scoped>
.delivery { width: 100%; margin-top: 8px; color: #606266; font-size: 13px; }
</style>
