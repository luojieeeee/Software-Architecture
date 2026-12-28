import http from './http'

// 公开：营业中门店列表（顾客端浏览用）
export function listOpenStores() {
  return http.get('/api/v1/stores/open')
}

// 管理端：门店详情 / 列表（按 id 取详情，列表暂用 open 代替）
export function getStore(id) {
  return http.get(`/api/v1/stores/${id}`)
}
