import http from './http'

// 可约时段（公开）
export function availableSlots(params) {
  return http.get('/api/v1/appointments/available-slots', { params })
}

// 创建预约
export function createAppointment(body) {
  return http.post('/api/v1/appointments', body)
}

// 我的预约（顾客）
export function myAppointments(memberId) {
  return http.get('/api/v1/appointments/my', { params: { memberId } })
}

// 分页查询（管理端）
export function pageAppointments(query, silent = false) {
  return http.get('/api/v1/appointments', { params: query, silent })
}

export function getAppointmentByNo(appointmentNo) {
  return http.get('/api/v1/appointments/by-no', { params: { appointmentNo } })
}

export function checkinAppointment(id) {
  return http.post('/api/v1/appointments/' + id + '/checkin')
}

export function getAppointment(id) {
  return http.get(`/api/v1/appointments/${id}`)
}

export function confirmAppointment(id) {
  return http.post(`/api/v1/appointments/${id}/confirm`)
}

export function cancelAppointment(id, reason) {
  return http.post(`/api/v1/appointments/${id}/cancel`, { reason })
}

export function startService(id) {
  return http.post(`/api/v1/appointments/${id}/start-service`)
}

export function completeAppointment(id) {
  return http.post(`/api/v1/appointments/${id}/complete`)
}

export function markNoShow(id) {
  return http.post(`/api/v1/appointments/${id}/no-show`)
}

export const rescheduleSlots = (id, barberId, date) => http.get('/api/v1/appointments/' + id + '/reschedule-slots', {
  params: { barberId, date }
})
export const rescheduleAppointment = (id, choice) => http.post('/api/v1/appointments/' + id + '/reschedule', choice)
