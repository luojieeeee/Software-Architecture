<template>
  <div v-loading="loading">
    <div class="toolbar">
      <el-radio-group v-model="range" @change="load">
        <el-radio-button :value="7">近 7 天</el-radio-button>
        <el-radio-button :value="30">近 30 天</el-radio-button>
        <el-radio-button :value="90">近 90 天</el-radio-button>
      </el-radio-group>
      <span class="period" v-if="data.from">统计区间：{{ data.from }} ~ {{ data.to }}</span>
    </div>

    <el-row :gutter="16" class="kpi-row">
      <el-col :span="6" v-for="k in kpis" :key="k.label">
        <el-card shadow="hover" class="kpi">
          <div class="kpi-label">{{ k.label }}</div>
          <div class="kpi-value" :style="{ color: k.color }">{{ k.value }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :md="16">
        <el-card header="营收趋势" class="chart-card">
          <div ref="trendRef" class="chart"></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="8">
        <el-card header="服务品类占比" class="chart-card">
          <div ref="pieRef" class="chart"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-card header="技师业绩排行" class="chart-card" style="margin-top:16px;">
      <div ref="rankRef" class="chart chart-tall"></div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import { dashboard, barberRank } from '@/api/report'
import { money, percent } from '@/utils/format'

const loading = ref(false)
const range = ref(30)
const data = reactive({ from: '', to: '', revenue: '0', orderCount: 0, avgPrice: '0', noShowCount: 0, noShowRate: 0, trend: [], categoryShares: [] })
const ranks = ref([])

const trendRef = ref(null)
const pieRef = ref(null)
const rankRef = ref(null)
let trendChart, pieChart, rankChart

const kpis = ref([])

async function load() {
  loading.value = true
  try {
    const d = await dashboard({ days: range.value })
    Object.assign(data, d)
    kpis.value = [
      { label: '营业额(元)', value: money(d.revenue), color: '#2b6cb0' },
      { label: '订单数', value: d.orderCount, color: '#16a34a' },
      { label: '客单价(元)', value: money(d.avgPrice), color: '#d97706' },
      { label: '爽约率', value: percent(d.noShowRate), color: '#dc2626' }
    ]
    ranks.value = await barberRank({ days: range.value })
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

function renderCharts() {
  if (trendRef.value && !trendChart) trendChart = echarts.init(trendRef.value)
  if (pieRef.value && !pieChart) pieChart = echarts.init(pieRef.value)
  if (rankRef.value && !rankChart) rankChart = echarts.init(rankRef.value)

  const trend = data.trend || []
  trendChart?.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 50, right: 20, top: 30, bottom: 30 },
    xAxis: { type: 'category', data: trend.map((t) => t.bizDate) },
    yAxis: [
      { type: 'value', name: '营收' },
      { type: 'value', name: '单数' }
    ],
    series: [
      { name: '营收', type: 'line', smooth: true, data: trend.map((t) => Number(t.revenue)), itemStyle: { color: '#2b6cb0' }, areaStyle: { opacity: 0.15 } },
      { name: '单数', type: 'bar', yAxisIndex: 1, data: trend.map((t) => t.orderCount), itemStyle: { color: '#93c5fd' } }
    ]
  })

  const shares = data.categoryShares || []
  pieChart?.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c}元 ({d}%)' },
    legend: { bottom: 0 },
    series: [{
      type: 'pie', radius: ['40%', '68%'], center: ['50%', '45%'],
      data: shares.map((s) => ({ name: s.categoryName, value: Number(s.revenue) })),
      label: { formatter: '{b}\n{d}%' }
    }]
  })

  rankChart?.setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 60, right: 20, top: 20, bottom: 30 },
    xAxis: { type: 'value', name: '营收(元)' },
    yAxis: { type: 'category', data: ranks.value.map((r) => r.barberName).reverse() },
    series: [{
      type: 'bar',
      data: ranks.value.map((r) => Number(r.revenue)).reverse(),
      itemStyle: { color: '#2b6cb0' },
      label: { show: true, position: 'right', formatter: (p) => money(p.value) }
    }]
  })
}

function resize() {
  trendChart?.resize(); pieChart?.resize(); rankChart?.resize()
}
window.addEventListener('resize', resize)

onMounted(() => {
  load()
})
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 16px; margin-bottom: 16px; }
.period { color: #909399; font-size: 13px; }
.kpi-row { margin-bottom: 16px; }
.kpi { text-align: center; }
.kpi-label { color: #909399; font-size: 13px; }
.kpi-value { font-size: 26px; font-weight: 700; margin-top: 8px; }
.chart-card { margin-bottom: 0; }
.chart { height: 300px; }
.chart-tall { height: 360px; }
</style>
