import http from './http'

export function getBarberSchedule(barberId, date) {
  return http.get(`/api/v1/barbers/${barberId}/schedules/${date}`)
}

export function saveBarberSchedule(barberId, date, schedule) {
  return http.put(`/api/v1/barbers/${barberId}/schedules/${date}`, schedule)
}

// 可预约技师（顾客端：只返回「在岗」技师，按门店 / 服务筛选）
export function listBookable(query) {
  return http.get('/api/v1/barbers/bookable', { params: query })
}

// 技师详情（公开）
export function getBarber(id) {
  return http.get(`/api/v1/barbers/${id}`)
}

// 技师分页（管理端：含休息 / 离职技师，权限 barber:manage）
export function pageBarbers(params) {
  return http.get('/api/v1/barbers', { params })
}

// 技师建档（新建后状态为「休息」，需店长排班上岗后才可被预约）
export function createBarber(body) {
  return http.post('/api/v1/barbers', body)
}
