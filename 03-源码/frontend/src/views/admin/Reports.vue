<template>
  <div>
    <h2 class="page-title">经营报表</h2>
    <el-card>
      <el-form inline class="filters">
        <el-form-item label="统计区间">
          <el-date-picker
            v-model="range"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="~"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" :loading="loading" @click="load">查询</el-button>
          <el-button :icon="Refresh" @click="doRefresh" :loading="refreshing">重新预计算</el-button>
        </el-form-item>
      </el-form>

      <el-alert
        v-if="!rows.length"
        title="暂无日报数据。点「重新预计算」会按 J4 相同幂等路径生成（演示/补数据用）。"
        type="info" :closable="false" style="margin-bottom:12px;"
      />

      <el-table :data="rows" v-loading="loading" empty-text="暂无数据">
        <el-table-column prop="bizDate" label="营业日" width="130" />
        <el-table-column label="门店/技师" width="150">
          <template #default="{ row }">
            <span v-if="row.barberId">门店#{{ row.storeId }} / 技师#{{ row.barberId }}</span>
            <span v-else>门店#{{ row.storeId }}（汇总）</span>
          </template>
        </el-table-column>
        <el-table-column label="营业额(元)" width="130">
          <template #default="{ row }">¥{{ money(row.revenue) }}</template>
        </el-table-column>
        <el-table-column prop="orderCount" label="订单数" width="100" />
        <el-table-column label="客单价(元)" width="130">
          <template #default="{ row }">¥{{ money(row.avgPrice) }}</template>
        </el-table-column>
        <el-table-column prop="noShowCount" label="爽约数" width="100" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { dailyReport, refreshDaily } from '@/api/report'
import { money, today, shiftDay } from '@/utils/format'
import { Search, Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const rows = ref([])
const loading = ref(false)
const refreshing = ref(false)
const range = ref([shiftDay(today(), -29), today()])

async function load() {
  loading.value = true
  try {
    const params = {}
    if (range.value && range.value.length === 2) {
      params.from = range.value[0]
      params.to = range.value[1]
    }
    rows.value = await dailyReport(params)
  } finally {
    loading.value = false
  }
}

async function doRefresh() {
  refreshing.value = true
  try {
    const n = await refreshDaily()
    ElMessage.success(`已重新预计算 ${n} 行日报`)
    load()
  } finally {
    refreshing.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.page-title { margin: 0 0 16px; font-size: 20px; color: #1a365d; }
.filters { margin-bottom: 12px; }
</style>
