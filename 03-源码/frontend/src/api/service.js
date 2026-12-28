import http from './http'

// 在售服务列表
export function listOnSale() {
  return http.get('/api/v1/services/on-sale')
}

export function getService(id) {
  return http.get(`/api/v1/services/${id}`)
}
