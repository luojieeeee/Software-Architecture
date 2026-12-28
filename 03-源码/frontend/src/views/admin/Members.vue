<template>
  <div>
    <h2 class="page-title">会员管理</h2>

    <el-card>
      <el-form inline>
        <el-form-item label="会员ID">
          <el-input v-model="lookupId" placeholder="输入会员ID" style="width:160px;" @keyup.enter="lookup" />
        </el-form-item>
        <el-button type="primary" :icon="Search" :loading="loading" @click="lookup">查询</el-button>
      </el-form>

      <el-empty v-if="!member" description="请输入会员ID查询" />

      <div v-else>
        <div class="member-head">
          <el-avatar :size="56" style="background:#2b6cb0">{{ member.memberNo?.slice(-2) }}</el-avatar>
          <div>
            <div class="m-name">{{ member.memberNo }} · {{ member.phoneMasked }}</div>
            <el-tag>{{ member.levelLabel }}</el-tag>
            <el-tag :type="member.status === 1 ? 'success' : 'danger'" effect="plain">{{ member.statusLabel }}</el-tag>
          </div>
        </div>
        <el-divider />
        <div class="stat">
          <div class="stat-item"><div class="num">¥{{ money(member.balance) }}</div><div class="lbl">储值余额</div></div>
          <div class="stat-item"><div class="num">{{ member.points }}</div><div class="lbl">积分</div></div>
          <div class="stat-item"><div class="num">¥{{ money(member.totalSpend) }}</div><div class="lbl">累计消费</div></div>
        </div>
        <el-divider />
        <el-space wrap>
          <el-button type="primary" @click="open('recharge')">储值充值</el-button>
          <el-button type="warning" @click="open('consume')">消费扣减</el-button>
          <el-button @click="open('refund')">退费</el-button>
          <el-button @click="open('points')">积分扣减</el-button>
          <el-button v-if="member.status === 1" type="danger" plain @click="freeze">冻结</el-button>
          <el-button v-else type="success" plain @click="unfreeze">解冻</el-button>
        </el-space>
      </div>
    </el-card>

    <el-dialog v-model="dlg.visible" :title="dlg.title" width="420px">
      <el-form label-width="90px">
        <el-form-item :label="dlg.amountLabel">
          <el-input-number v-model="dlg.amount" :min="dlg.min" :precision="dlg.precision" :step="dlg.step" style="width:100%" />
        </el-form-item>
        <el-form-item :label="dlg.bizLabel">
          <el-input v-model="dlg.biz" :placeholder="dlg.bizPh" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg.visible=false">取消</el-button>
        <el-button type="primary" :loading="acting" @click="submit">确认</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { getMember, recharge, consume, refund, deductPoints, balanceLogs, pointLogs } from '@/api/member'
import { money } from '@/utils/format'
import { Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const member = ref(null)
const lookupId = ref(auth.user?.memberId || '')
const loading = ref(false)
const acting = ref(false)

const dlg = reactive({
  visible: false, mode: '', title: '',
  amountLabel: '金额', amount: 100, min: 0.01, precision: 2, step: 50,
  bizLabel: '业务单号', biz: '', bizPh: ''
})

async function lookup() {
  if (!lookupId.value) return ElMessage.warning('请输入会员ID')
  loading.value = true
  try {
    member.value = await getMember(Number(lookupId.value))
  } finally { loading.value = false }
}

function open(mode) {
  dlg.mode = mode
  dlg.visible = true
  if (mode === 'recharge') { dlg.title = '储值充值'; dlg.amountLabel = '充值金额'; dlg.amount = 500; dlg.min = 0.01; dlg.bizLabel = '业务单号'; dlg.bizPh = 'PAY...' }
  if (mode === 'consume') { dlg.title = '消费扣减'; dlg.amountLabel = '消费金额'; dlg.amount = 100; dlg.min = 0.01; dlg.bizLabel = '业务单号'; dlg.bizPh = 'AP...' }
  if (mode === 'refund') { dlg.title = '退费'; dlg.amountLabel = '退费金额'; dlg.amount = 100; dlg.min = 0.01; dlg.bizLabel = '业务单号'; dlg.bizPh = 'RF...' }
  if (mode === 'points') { dlg.title = '积分扣减'; dlg.amountLabel = '扣减积分'; dlg.amount = 10; dlg.min = 1; dlg.precision = 0; dlg.step = 10; dlg.bizLabel = '原因'; dlg.bizPh = '兑换礼品' }
}

async function submit() {
  if (!dlg.biz) return ElMessage.warning('请填写' + dlg.bizLabel)
  acting.value = true
  try {
    const id = member.value.id
    const body = dlg.mode === 'points'
      ? { points: dlg.amount, bizNo: dlg.biz }
      : { amount: dlg.amount, bizNo: dlg.biz }
    if (dlg.mode === 'recharge') await recharge(id, body)
    if (dlg.mode === 'consume') await consume(id, body)
    if (dlg.mode === 'refund') await refund(id, body)
    if (dlg.mode === 'points') await deductPoints(id, body)
    ElMessage.success('操作成功')
    dlg.visible = false
    lookup()
  } finally { acting.value = false }
}

async function freeze() {
  await http.post(`/api/v1/members/${member.value.id}/freeze`)
  ElMessage.success('已冻结'); lookup()
}
async function unfreeze() {
  await http.post(`/api/v1/members/${member.value.id}/unfreeze`)
  ElMessage.success('已解冻'); lookup()
}

onMounted(() => { if (lookupId.value) lookup() })
</script>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.member-head { display: flex; align-items: center; gap: 14px; }
.m-name { font-weight: 700; margin-bottom: 6px; }
.stat { display: flex; justify-content: space-around; text-align: center; }
.stat-item .num { font-size: 20px; font-weight: 700; color: #2b6cb0; }
.stat-item .lbl { font-size: 12px; color: #909399; margin-top: 4px; }
</style>
