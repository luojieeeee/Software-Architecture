import { createRouter, createWebHashHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { isCustomerApk } from '@/api/demoServer'

const routes = [
  { path: '/password-reset', component: () => import('@/views/PasswordReset.vue'), meta: { title: '找回密码' } },
  { path: '/walk-in-review/:token', component: () => import('@/views/WalkInReview.vue'), meta: { title: '服务评价' } },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/Register.vue'),
    meta: { title: '顾客注册' }
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录' }
  },
  {
    path: '/customer',
    component: () => import('@/views/customer/CustomerLayout.vue'),
    meta: { role: 'CUSTOMER', requiresAuth: true },
    children: [
      { path: '', redirect: '/customer/home' },
      { path: 'home', name: 'c-home', component: () => import('@/views/customer/Home.vue'), meta: { title: '门店与技师' } },
      { path: 'book', name: 'c-book', component: () => import('@/views/customer/Book.vue'), meta: { title: '预约理发' } },
      { path: 'my', name: 'c-my', component: () => import('@/views/customer/MyAppointments.vue'), meta: { title: '我的预约' } },
      { path: 'queue', name: 'c-queue', component: () => import('@/views/customer/Queue.vue'), meta: { title: '排队叫号' } },
      { path: 'notices', component: () => import('@/views/customer/Notices.vue'), meta: { title: '消息中心' } },
      { path: 'phone', component: () => import('@/views/customer/PhoneVerification.vue'), meta: { title: '验证手机号' } },
      { path: 'member', name: 'c-member', component: () => import('@/views/customer/Member.vue'), meta: { title: '我的会员' } }
    ]
  },
  ...(!isCustomerApk ? [{
    path: '/admin',
    component: () => import('@/views/admin/AdminLayout.vue'),
    meta: { role: 'STAFF', requiresAuth: true },
    children: [
      { path: '', redirect: () => useAuthStore().hasPerm('report:read') ? '/admin/dashboard' : '/admin/queue' },
      { path: 'closures', component: () => import('@/views/admin/Closures.vue'), meta: { title: '临时停业与请假', permission: 'appointment:cancel' } },
      { path: 'shifts', component: () => import('@/views/admin/Shifts.vue'), meta: { title: '交班对账', permission: 'report:read' } },
      { path: 'demo-inbox', component: () => import('@/views/admin/DemoInbox.vue'), meta: { title: '演示短信收件箱', adminOnly: true } },
      { path: 'users', component: () => import('@/views/admin/Users.vue'), meta: { title: '账号管理', adminOnly: true } },
      { path: 'dashboard', name: 'a-dashboard', component: () => import('@/views/admin/Dashboard.vue'), meta: { title: '经营看板', permission: 'report:read' } },
      { path: 'appointments', name: 'a-appointments', component: () => import('@/views/admin/Appointments.vue'), meta: { title: '预约管理' } },
      { path: 'queue', name: 'a-queue', component: () => import('@/views/admin/QueueManage.vue'), meta: { title: '排队叫号' } },
      { path: 'service-records', name: 'a-service-records', component: () => import('@/views/admin/ServiceRecords.vue'), meta: { title: '服务记录' } },
      { path: 'barbers', name: 'a-barbers', component: () => import('@/views/admin/Barbers.vue'), meta: { title: '技师管理', permission: 'barber:manage' } },
      { path: 'members', name: 'a-members', component: () => import('@/views/admin/Members.vue'), meta: { title: '会员管理', permission: 'member:read' } },
      { path: 'reviews', name: 'a-reviews', component: () => import('@/views/admin/Reviews.vue'), meta: { title: '技师评价', permission: 'review:read' } },
      { path: 'reports', name: 'a-reports', component: () => import('@/views/admin/Reports.vue'), meta: { title: '经营报表', permission: 'report:read' } }
    ]
  }] : []),
  { path: '/', redirect: '/login' },
  { path: '/:pathMatch(.*)*', redirect: '/login' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (!to.meta.requiresAuth) return true
  if (!auth.isLoggedIn) return { path: '/login' }
  // 角色校验
  if (to.meta.role === 'CUSTOMER' && !auth.isCustomer) {
    return { path: isCustomerApk ? '/login' : '/admin' }
  }
  if (to.meta.role === 'STAFF' && !auth.isStaff) return { path: '/customer/home' }
  if (to.meta.adminOnly && auth.role !== 'ADMIN') return { path: '/admin' }
  if (to.meta.permission && !auth.hasPerm(to.meta.permission)) return { path: '/admin' }
  return true
})

export default router
