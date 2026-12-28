import http from './http'

function qs(extra) {
  return extra || {}
}

// 经营看板
export function dashboard(params) {
  return http.get('/api/v1/report/dashboard', { params: qs(params) })
}

// 技师业绩排行
export function barberRank(params) {
  return http.get('/api/v1/report/barber-rank', { params: qs(params) })
}

// 营业额日报
export function dailyReport(params) {
  return http.get('/api/v1/report/daily', { params: qs(params) })
}

// 手工触发日报预计算
export function refreshDaily(bizDate) {
  return http.post('/api/v1/report/daily/refresh', null, {
    params: bizDate ? { bizDate } : {}
  })
}
