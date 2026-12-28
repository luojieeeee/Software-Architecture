<script setup>
import { onMounted, shallowRef } from 'vue'
import { ElMessage } from 'element-plus'
import PhoneCodeField from '@/components/PhoneCodeField.vue'
import { phoneVerified, verifyPhone } from '@/api/verification'

const phone = shallowRef('')
const proof = shallowRef(null)
const verified = shallowRef(null)
const saving = shallowRef(false)
onMounted(async () => {
  try { verified.value = await phoneVerified() } catch { /* API feedback is shown centrally. */ }
})

async function submit() {
  if (!proof.value || saving.value) return
  saving.value = true
  try {
    await verifyPhone(proof.value)
    verified.value = true
    ElMessage.success('手机号已验证')
  } catch { /* API feedback is shown centrally. */ }
  finally { saving.value = false }
}
</script>

<template>
  <el-card class="verification">
    <h2>验证手机号</h2>
    <el-result v-if="verified" icon="success" title="手机号已验证" />
    <el-form v-else-if="verified === false" label-position="top" @submit.prevent="submit">
      <p>验证注册时绑定的手机号，便于找回密码。</p>
      <el-form-item label="已绑定手机号"><el-input v-model.trim="phone" inputmode="tel" maxlength="11" /></el-form-item>
      <PhoneCodeField v-model="proof" :phone="phone" purpose="VERIFY" />
      <el-button native-type="submit" type="primary" :disabled="!proof" :loading="saving">完成验证</el-button>
    </el-form>
  </el-card>
</template>

<style scoped>
.verification { max-width: 480px; }
</style>
