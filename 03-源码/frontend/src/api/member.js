import http from './http'

export function getMember(id, silent = false) {
  return http.get(`/api/v1/members/${id}`, { silent })
}

export function consumptions(id, silent = false) {
  return http.get(`/api/v1/members/${id}/consumptions`, { silent })
}

export function recharge(id, body) {
  return http.post(`/api/v1/members/${id}/recharge`, body)
}

export function consume(id, body) {
  return http.post(`/api/v1/members/${id}/consume`, body)
}

export function refund(id, body) {
  return http.post(`/api/v1/members/${id}/refund`, body)
}

export function deductPoints(id, body) {
  return http.post(`/api/v1/members/${id}/points/deduct`, body)
}

export function balanceLogs(id, silent = false) {
  return http.get(`/api/v1/members/${id}/balance-logs`, { silent })
}

export function pointLogs(id, silent = false) {
  return http.get(`/api/v1/members/${id}/point-logs`, { silent })
}
