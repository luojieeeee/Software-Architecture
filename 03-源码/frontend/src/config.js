// 全局静态配置：角色、状态码映射、预约/队列状态枚举
export const ROLE_LABELS = {
  ADMIN: '系统管理员',
  MANAGER: '门店店长',
  BARBER: '技师',
  CUSTOMER: '顾客'
}

// 预约状态：与后端 AppointmentStatus 对齐（code → 中文 + tag 类型）
export const APPT_STATUS = {
  0: { label: '待确认', type: 'info' },
  1: { label: '已确认', type: 'primary' },
  2: { label: '服务中', type: 'warning' },
  3: { label: '已完成', type: 'success' },
  4: { label: '已取消', type: 'danger' },
  5: { label: '爽约', type: 'danger' },
  6: { label: '服务结束待支付', type: 'warning' }
}

export const PAYMENT_STATUS = {
  1: '待支付', 2: '已支付', 3: '退款中', 4: '已退款', 5: '支付失败', 6: '已关闭'
}

export const PAY_TYPES = { 1: '余额支付', 2: '模拟在线支付', 3: '到店付款' }

// 队列状态：与后端 QueueStatus 对齐
export const QUEUE_STATUS = {
  1: { label: '等待中', type: 'info' },
  2: { label: '已叫号', type: 'warning' },
  3: { label: '服务中', type: 'primary' },
  4: { label: '已完成', type: 'success' },
  5: { label: '已跳过', type: 'danger' }
}

// 门店状态
export const STORE_STATUS = {
  0: { label: '已停业', type: 'danger' },
  1: { label: '营业中', type: 'success' }
}
