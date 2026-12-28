import http from './http'

// 创建评价（仅顾客本人、已完成预约，FR-06）
export function createReview(body) {
  return http.post('/api/v1/reviews', body)
}

// 按技师查询评价列表（管理端按本店过滤）
export function listReviewsByBarber(barberId) {
  return http.get('/api/v1/reviews', { params: { barberId } })
}
