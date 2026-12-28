import http from './http'

// 按预约查询支付单（顾客查本人 / 管理端查本店）
export function getPaymentByAppointment(appointmentId) {
  return http.get('/api/v1/payments', { params: { appointmentId } })
}

// 模拟支付（顾客本人 / 店员代付）
export function payOrder(id, payType = 2) {
  return http.post(`/api/v1/payments/${id}/pay`, null, { params: { payType } })
}

// 退款（管理员 / 店长，仅本店）
export function refundOrder(id) {
  return http.post(`/api/v1/payments/${id}/refund`)
}
