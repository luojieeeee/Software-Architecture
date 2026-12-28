import { defineStore } from 'pinia'
import { login as apiLogin, register as apiRegister, me as apiMe } from '@/api/auth'
import { isCustomerApk } from '@/api/demoServer'
import {
  getToken,
  setToken,
  clearAuth,
  saveUser,
  loadUser
} from '@/api/http'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: getToken() || '',
    user: loadUser() || null
  }),
  getters: {
    isLoggedIn: (s) => !!s.token,
    role: (s) => s.user?.role || '',
    roleLabel: (s) => {
      const map = { ADMIN: '系统管理员', MANAGER: '门店店长', BARBER: '技师', CUSTOMER: '顾客' }
      return map[s.user?.role] || s.user?.role || ''
    },
    permissions: (s) => s.user?.permissions || [],
    isCustomer: (s) => s.user?.role === 'CUSTOMER',
    isStaff: (s) => ['ADMIN', 'MANAGER', 'BARBER'].includes(s.user?.role)
  },
  actions: {
    async login(username, password) {
      const res = await apiLogin(username, password)
      return this.acceptSession(res)
    },
    async register(details) {
      const res = await apiRegister(details)
      return this.acceptSession(res)
    },
    acceptSession(res) {
      if (isCustomerApk && res.user.role !== 'CUSTOMER') {
        throw new Error('请使用顾客账号登录')
      }
      this.token = res.token
      this.user = res.user
      setToken(res.token)
      saveUser(res.user)
      return res.user
    },
    async fetchMe() {
      const u = await apiMe()
      this.user = u
      saveUser(u)
      return u
    },
    // 用已存 token 刷新登录态（页面刷新后）
    async restore() {
      if (!this.token) return false
      try {
        const u = await apiMe()
        this.user = u
        saveUser(u)
        return true
      } catch {
        this.logout()
        return false
      }
    },
    hasPerm(code) {
      return this.permissions.includes(code)
    },
    logout() {
      clearAuth()
      this.token = ''
      this.user = null
    }
  }
})
