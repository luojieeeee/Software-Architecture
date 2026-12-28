// 通用格式化工具

// 金额：后端以字符串返回（"1234.00"），前端按元展示
export function money(v) {
  if (v == null || v === '') return '0.00'
  const n = Number(v)
  if (Number.isNaN(n)) return String(v)
  return n.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

// 百分比：0.1234 -> 12.34%
export function percent(v, digits = 2) {
  if (v == null) return '0%'
  return (Number(v) * 100).toFixed(digits) + '%'
}

// 日期 YYYY-MM-DD
export function fmtDate(v) {
  if (!v) return ''
  if (typeof v === 'string') return v.slice(0, 10)
  // 处理后端 LocalDateTime 字符串
  return String(v).slice(0, 10)
}

// 日期时间 YYYY-MM-DD HH:mm
export function fmtDateTime(v) {
  if (!v) return ''
  return String(v).slice(0, 16).replace('T', ' ')
}

// 处理后端 LocalTime —— 形如 "14:00" 或完整时间戳
export function fmtTime(v) {
  if (!v) return ''
  return String(v).slice(11, 16) || String(v).slice(0, 5)
}

function localDateString(date) {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return date.getFullYear() + '-' + month + '-' + day
}

// 今天 YYYY-MM-DD
export function today() {
  return localDateString(new Date())
}

// 偏移 N 天
export function shiftDay(base, n) {
  const date = base ? new Date(base + 'T00:00:00') : new Date()
  date.setDate(date.getDate() + n)
  return localDateString(date)
}
