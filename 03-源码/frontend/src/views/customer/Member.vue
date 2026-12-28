<script setup>
import { ref } from 'vue'
import { getMember, consumptions, balanceLogs as apiBalanceLogs, pointLogs as apiPointLogs } from '@/api/member'
import { useAuthStore } from '@/stores/auth'
import { usePolling } from '@/composables/usePolling'
import { money, fmtDateTime } from '@/utils/format'
import { PAY_TYPES } from '@/config'
import RechargeDialog from '@/components/RechargeDialog.vue'

const auth = useAuthStore()
const member = ref(null)
const spending = ref([])
const balanceLogs = ref([])
const pointLogs = ref([])
const activeTab = ref('consumption')
const rechargeVisible = ref(false)
const loading = ref(false)
let generation = 0

async function load(silent = false) {
  const memberId = auth.user?.memberId
  if (!memberId) return
  const request = ++generation
  if (!silent) loading.value = true
  try {
    const result = await Promise.all([
      getMember(memberId, silent), consumptions(memberId, silent), apiBalanceLogs(memberId, silent), apiPointLogs(memberId, silent)
    ])
    if (request !== generation) return
    member.value = result[0]
    spending.value = result[1]
    balanceLogs.value = result[2]
    pointLogs.value = result[3]
  } finally {
    if (request === generation) loading.value = false
  }
}
usePolling(() => load(true), 5000)
</script>

<template>
  <div v-loading="loading">
    <h2 class="page-title">我的会员</h2>
    <router-link to="/customer/phone">手机号验证</router-link>
    <el-card v-if="member" class="membership">
      <div class="member-head">
        <div>
          <strong>{{ member.memberNo }}</strong>
          <div class="tags">
            <el-tag :type="member.membershipType === 1 ? 'warning' : 'info'">{{ member.membershipLabel }}</el-tag>
            <el-tag :type="member.status === 1 ? 'success' : 'danger'">{{ member.statusLabel }}</el-tag>
          </div>
        </div>
        <el-button type="primary" :disabled="member.status !== 1" @click="rechargeVisible = true">储值充值</el-button>
      </div>
      <p class="hint">{{ member.membershipType === 1 ? '新预约享服务原价 8.8 折，三种付款方式均适用，余额用完仍保留身份。' : '普通会员可使用模拟在线支付或到店付款。首次充值成功后成为超级会员，新预约享 8.8 折并可使用余额支付。' }}</p>
      <p class="hint">预约锁定当时会员身份及金额。充值满 500 赠 30，满 1000 赠 80，满 2000 赠 200。</p>
      <div class="stats">
        <div><strong>¥{{ money(member.balance) }}</strong><span>储值余额</span></div>
        <div><strong>{{ member.points }}</strong><span>可用积分</span></div>
        <div><strong>¥{{ money(member.totalSpend) }}</strong><span>累计消费</span></div>
      </div>
    </el-card>
    <el-card>
      <div class="ledger-head"><span>交易记录</span><el-button text @click="load()">刷新</el-button></div>
      <el-tabs v-model="activeTab">
        <el-tab-pane label="消费记录" name="consumption">
          <el-empty v-if="!spending.length" description="暂无消费记录" />
          <article v-for="record in spending" :key="record.id" class="consumption">
            <div class="record-head"><strong>{{ record.serviceName }}</strong><span>¥{{ money(record.amount) }}</span></div>
            <p>{{ PAY_TYPES[record.payType] }} · {{ record.refunded ? '已退款' : '支付成功' }}</p>
            <p class="hint">预约 {{ record.appointmentNo }}</p>
            <p class="hint">{{ fmtDateTime(record.createdAt) }}<template v-if="record.refunded"> · 退款于 {{ fmtDateTime(record.refundedAt) }}</template></p>
          </article>
        </el-tab-pane>
        <el-tab-pane label="储值流水" name="balance">
          <el-table :data="balanceLogs" size="small" empty-text="暂无流水">
            <el-table-column prop="bizTypeLabel" label="类型" width="100" />
            <el-table-column label="金额" width="100"><template #default="{ row }">¥{{ money(row.amount) }}</template></el-table-column>
            <el-table-column label="余额" width="100"><template #default="{ row }">¥{{ money(row.balanceAfter) }}</template></el-table-column>
            <el-table-column prop="bizNo" label="业务单号" min-width="180" />
            <el-table-column label="时间" min-width="160"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
          </el-table>
        </el-tab-pane>
        <el-tab-pane label="积分流水" name="points">
          <el-table :data="pointLogs" size="small" empty-text="暂无流水">
            <el-table-column prop="bizTypeLabel" label="类型" width="100" />
            <el-table-column prop="points" label="变动" width="80" />
            <el-table-column prop="pointsAfter" label="积分余额" width="95" />
            <el-table-column prop="bizNo" label="业务单号" min-width="180" />
            <el-table-column label="时间" min-width="160"><template #default="{ row }">{{ fmtDateTime(row.createdAt) }}</template></el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>
    <RechargeDialog v-if="member" v-model="rechargeVisible" :member-id="member.id" @updated="load()" />
  </div>
</template>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.membership { margin-bottom: 16px; }
.member-head, .record-head, .ledger-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.tags { display: flex; gap: 8px; margin-top: 8px; }
.stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-top: 20px; text-align: center; }
.stats strong { display: block; font-size: clamp(15px, 4vw, 22px); color: #2b6cb0; }
.stats span { font-size: 12px; color: #737b89; }
.hint { font-size: 12px; color: #737b89; line-height: 1.7; overflow-wrap: anywhere; }
.consumption { padding: 12px 0; border-bottom: 1px solid #ebeef5; }
.consumption p { margin: 6px 0 0; font-size: 13px; }
.record-head span { color: #2b6cb0; font-weight: 700; }
</style>
