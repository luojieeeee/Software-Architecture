// 端到端验证：顾客取号 → 管理端叫号 → 顾客端弹出"轮到您了"通知
import puppeteer from 'puppeteer-core'

const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const BASE = 'http://localhost:5173'
const API = 'http://localhost:8080'
const wait = (ms) => new Promise((r) => setTimeout(r, ms))

async function apiLogin(user, pwd) {
  const r = await fetch(API + '/api/v1/auth/login', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username: user, password: pwd })
  })
  const j = await r.json()
  if (j.code !== 200 || !j.data?.token) throw new Error(`${user} 登录失败: ${JSON.stringify(j)}`)
  return j.data.token
}
async function apiCall(token, path, method = 'POST', body) {
  const r = await fetch(API + path, {
    method,
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token },
    body: body ? JSON.stringify(body) : undefined
  })
  return r.json()
}

const browser = await puppeteer.launch({
  executablePath: CHROME, headless: true,
  args: ['--no-sandbox', '--disable-setuid-sandbox', '--disable-dev-shm-usage'],
})
const page = await browser.newPage()
await page.setViewport({ width: 375, height: 812, isMobile: true, hasTouch: true, deviceScaleFactor: 2 })

// 顾客登录
await page.goto(BASE + '/#/login', { waitUntil: 'networkidle2' })
await wait(600)
await page.type('input[placeholder="用户名"]', 'customer01')
await page.type('input[placeholder="密码"]', 'customer123')
await page.click('button.login-btn')
await page.waitForFunction(() => location.hash.includes('/home') || location.hash.includes('/dashboard'), { timeout: 15000 })
await wait(800)

// 1) 顾客取号（直连 API 建票，再以 sessionStorage 恢复触发组件进入"我的排队"跟踪）
await page.goto(BASE + '/#/customer/queue', { waitUntil: 'networkidle2' })
await wait(800)
const ticket = await page.evaluate(async () => {
  const token = localStorage.getItem('jianai_token')
  const r = await fetch('/api/v1/queue/checkin', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token },
    body: JSON.stringify({ storeId: 1, barberId: 1 })
  })
  return r.json()
})
console.log('[verify] 顾客取号 ->', ticket.code === 200 ? `${ticket.data.ticketNo} (id=${ticket.data.id})` : 'FAIL ' + JSON.stringify(ticket))
const ticketId = ticket.data.id
// 写入 sessionStorage（dev 环境绕过 UI 操作），刷新后 onMounted 会恢复并开始轮询
await page.evaluate((t) => {
  sessionStorage.setItem('jianai_my_ticket', JSON.stringify({
    id: t.id, ticketNo: t.ticketNo, storeId: t.storeId,
    barberId: t.barberId, seqNo: t.seqNo, status: t.status
  }))
}, ticket.data)
await page.reload({ waitUntil: 'networkidle2' })
await page.goto(BASE + '/#/customer/queue', { waitUntil: 'networkidle2' })
await wait(1500)

// 2) 我的排队卡片出现
const hasCard = await page.evaluate(() => !!document.querySelector('.my-ticket'))
console.log('[verify] 顾客端「我的排队」卡片出现 =', hasCard)

// 3) 管理端（manager01, store=1）叫号
const mgrToken = await apiLogin('manager01', 'manager123')
const callResp = await apiCall(mgrToken, `/api/v1/queue/${ticketId}/call`)
console.log('[verify] 管理端叫号 ->', callResp.code === 200 ? `status=${callResp.data.statusLabel}` : 'FAIL ' + JSON.stringify(callResp))

// 4) 顾客端轮询（3s）→ 应弹出「轮到您了」
let notified = false
for (let i = 0; i < 8; i++) {
  await wait(1000)
  notified = await page.evaluate(() =>
    [...document.querySelectorAll('.el-notification')].some((n) => n.innerText.includes('轮到您了'))
  )
  if (notified) { console.log(`[verify] 顾客端收到叫号通知（第 ${i + 1}s）`); break }
}
await page.screenshot({ path: 'screenshots/verify_call_notify.png' })
console.log('[verify] 叫号通知弹出 =', notified)
await browser.close()
process.exit(notified ? 0 : 1)
