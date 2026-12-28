import axios from 'axios'
import { ElMessage } from 'element-plus'
import { getDemoServer, isCustomerApk } from './demoServer'

const TOKEN_KEY = 'jianai_token'
const USER_KEY = 'jianai_user'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}
export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token)
}
export function clearAuth() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}
export function saveUser(user) {
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}
export function loadUser() {
  const raw = localStorage.getItem(USER_KEY)
  try {
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

// 统一返回体：{ code, message, data, timestamp } —— code 200 成功
const SUCCESS = 200

// VITE_API_BASE 留空 = 同源相对路径（配合 vite dev server 的 /api 代理转发到 :8080），
// 这样手机/同网设备只需访问 http://<电脑IP>:5173 即可，无需在手机上直连后端、也不受 CORS 限制。
// 若显式配置（如 http://localhost:8080）则前端直连该地址。
const apiBase = import.meta.env.VITE_API_BASE
const http = axios.create({
  baseURL: (apiBase === undefined || apiBase === '') ? '' : apiBase,
  timeout: 15000
})

http.interceptors.request.use((cfg) => {
  if (isCustomerApk) cfg.baseURL = getDemoServer()
  const t = getToken()
  if (t && !cfg.skipAuth) {
    cfg.headers.Authorization = `Bearer ${t}`
  }
  return cfg
})

http.interceptors.response.use(
  (resp) => {
    const body = resp.data
    // 非统一包装（不应出现）直接返回
    if (body == null || typeof body.code === 'undefined') {
      return body
    }
    if (body.code === SUCCESS) {
      return body.data
    }
    // 业务失败：提示 + 抛出
    const msg = body.message || '请求失败'
    if (!resp.config.silent) ElMessage.error(msg)
    return Promise.reject(new Error(msg))
  },
  (err) => {
    const status = err.response?.status
    const data = err.response?.data
    let msg = '网络错误'
    if (status === 401) {
      msg = '登录已失效，请重新登录'
      clearAuth()
      setTimeout(() => {
        if (location.hash !== '#/login') location.hash = '#/login'
      }, 300)
    } else if (data && data.message) {
      msg = data.message
    } else if (isCustomerApk && !status) {
      msg = '无法连接答辩电脑，请确认后端正在运行、地址正确且手机和电脑连接同一 Wi-Fi'
    } else if (err.message) {
      msg = err.message
    }
    if (!err.config?.silent || status === 401) ElMessage.error(msg)
    return Promise.reject(err)
  }
)

export default http
