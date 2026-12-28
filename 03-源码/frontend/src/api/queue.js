import http from './http'

// 签到入队
export function checkin(body) {
  return http.post('/api/v1/queue/checkin', body)
}

// 当前活跃队列（店长/技师按 storeId 过滤）
export function getQueue(storeId, silent = false) {
  return http.get('/api/v1/queue', { params: storeId ? { storeId } : {}, silent })
}

export function getMyTicket(silent = false) {
  return http.get('/api/v1/queue/mine', { silent })
}

export function startWalkIn(id, minutes) {
  return http.post('/api/v1/queue/' + id + '/start', null, { params: { minutes } })
}

export function startWalkInProject(id, serviceId) {
  return http.post(`/api/v1/queue/${id}/start`, null, { params: { serviceId } })
}

export function serviceRecords(params, silent = false) {
  return http.get('/api/v1/queue/service-records', { params, silent })
}

export function finishWalkIn(id) {
  return http.post('/api/v1/queue/' + id + '/finish')
}

// 叫号
export function callTicket(id) {
  return http.post(`/api/v1/queue/${id}/call`)
}

// 跳过
export function skipTicket(id) {
  return http.post(`/api/v1/queue/${id}/skip`)
}
