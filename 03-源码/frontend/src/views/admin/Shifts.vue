<script setup>
import { computed, onMounted, reactive, shallowRef, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { operationStores, shiftHistory, shiftPreview, closeShift, exportShift } from '@/api/operations'
import { fmtDateTime, money, today } from '@/utils/format'
import { PAY_TYPES } from '@/config'

const stores = shallowRef([])
const history = shallowRef([])
const preview = shallowRef(null)
const busy = shallowRef(false)
const form = reactive({ storeId: null, start: '', end: '', openingCash: 0, countedCash: 0, note: '' })
const expected = computed(() => Number(form.openingCash) + Number(preview.value?.cashNet || 0))
const difference = computed(() => Math.round((Number(form.countedCash) - expected.value) * 100) / 100)
const range = computed(() => ({ storeId: form.storeId, start: form.start, end: form.end }))
const channels = computed(() => [3, 1, 2].map(payType => preview.value?.channels.find(c => c.payType === payType) || { payType, received: 0, refunded: 0 }))

function endNow() {
  const now = new Date()
  const clock = [now.getHours(), now.getMinutes(), now.getSeconds()].map(v => String(v).padStart(2, '0')).join(':')
  form.end = today() + 'T' + clock
}

async function load() {
  if (!form.storeId) return
  const storeId = form.storeId
  const items = await shiftHistory(storeId)
  if (form.storeId !== storeId) return
  history.value = items
  form.start = items[0]?.endsAt || today() + 'T00:00:00'
  endNow()
}

onMounted(async () => {
  try {
    stores.value = await operationStores()
    form.storeId = stores.value[0]?.id ?? null
  } catch { /* API feedback is shown centrally. */ }
})
watch(() => form.storeId, async () => {
  history.value = []
  try { await load() } catch { /* API feedback is shown centrally. */ }
})
watch(range, () => { preview.value = null }, { flush: 'sync' })

async function calculate() {
  if (busy.value) return
  busy.value = true
  try { preview.value = await shiftPreview(range.value) }
  catch { /* API feedback is shown centrally. */ }
  finally { busy.value = false }
}

async function submit() {
  if (!preview.value || busy.value) return
  busy.value = true
  try {
    await ElMessageBox.confirm('确认账目和实点现金后提交本班交接记录？', '确认交班')
    await closeShift(form.storeId, {
      startsAt: form.start, endsAt: form.end, observedCashNet: preview.value.cashNet,
      openingCash: form.openingCash, countedCash: form.countedCash, note: form.note
    })
    form.note = ''
    form.openingCash = 0
    form.countedCash = 0
    await load()
    ElMessage.success('交班已记录')
  } catch { /* API feedback is shown centrally. */ }
  finally { busy.value = false }
}

async function download(row) {
  try {
    const params = row ? { storeId: form.storeId, start: row.startsAt, end: row.endsAt } : range.value
    const url = URL.createObjectURL(await exportShift(params))
    const link = document.createElement('a')
    link.href = url
    link.download = '剪爱交班流水.csv'
    link.click()
    setTimeout(() => URL.revokeObjectURL(url), 1000)
  } catch { /* API feedback is shown centrally. */ }
}
</script>

<template>
  <section class="shifts">
    <h2>门店交班对账</h2>
    <el-card>
      <el-form inline :disabled="busy">
        <el-form-item label="门店"><el-select v-model="form.storeId" style="width: 180px"><el-option v-for="s in stores" :key="s.id" :value="s.id" :label="s.name" /></el-select></el-form-item>
        <el-form-item label="班次开始"><el-date-picker v-model="form.start" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" :disabled="history.length > 0" /></el-form-item>
        <el-form-item label="班次结束"><el-date-picker v-model="form.end" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" /></el-form-item>
        <el-button @click="endNow">截至现在</el-button>
        <el-button type="primary" :disabled="!form.storeId || !form.start || !form.end" @click="calculate">核对流水</el-button>
      </el-form>
      <template v-if="preview">
        <el-table :data="channels">
          <el-table-column label="付款方式"><template #default="{ row }">{{ PAY_TYPES[row.payType] }}</template></el-table-column>
          <el-table-column label="收款"><template #default="{ row }">¥{{ money(row.received) }}</template></el-table-column>
          <el-table-column label="退款"><template #default="{ row }">¥{{ money(row.refunded) }}</template></el-table-column>
        </el-table>
        <el-form class="count" label-position="top" :disabled="busy" @submit.prevent="submit">
          <el-form-item label="备用金"><el-input-number v-model="form.openingCash" :min="0" :precision="2" /></el-form-item>
          <el-form-item label="实点现金"><el-input-number v-model="form.countedCash" :min="0" :precision="2" /></el-form-item>
          <p>应有现金 ¥{{ money(expected) }} · 差额 ¥{{ money(difference) }}</p>
          <el-form-item label="差额说明" :required="difference !== 0"><el-input v-model.trim="form.note" maxlength="250" /></el-form-item>
          <el-button type="primary" native-type="submit" :disabled="difference !== 0 && !form.note">确认交班</el-button>
          <el-button @click="download()">导出本班流水</el-button>
        </el-form>
      </template>
    </el-card>
    <el-card>
      <h3>交班记录</h3>
      <el-table :data="history">
        <el-table-column label="开始" min-width="145"><template #default="{ row }">{{ fmtDateTime(row.startsAt) }}</template></el-table-column>
        <el-table-column label="结束" min-width="145"><template #default="{ row }">{{ fmtDateTime(row.endsAt) }}</template></el-table-column>
        <el-table-column prop="expectedCash" label="应有现金" />
        <el-table-column prop="countedCash" label="实点现金" />
        <el-table-column prop="difference" label="差额" />
        <el-table-column prop="note" label="备注" />
        <el-table-column prop="closedBy" label="交班账号 ID" />
        <el-table-column label="流水"><template #default="{ row }"><el-button link @click="download(row)">导出</el-button></template></el-table-column>
      </el-table>
    </el-card>
  </section>
</template>

<style scoped>
.shifts { display: grid; gap: 16px; }
.shifts h2, .shifts h3 { margin: 0 0 12px; }
.count { margin-top: 16px; }
</style>
