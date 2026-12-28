// 剪爱 Jian.Ai 演示录屏/截图脚本（puppeteer-core + 本机 Chrome）
// 驱动真实运行的前端 dev server(:5173) → 跨域后端(:8080)，
// 登录 顾客/管理员 两个角色，截关键页面，并录制整段会话视频。
import puppeteer from 'puppeteer-core'
import path from 'path'
import fs from 'fs'

const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const BASE = 'http://localhost:5173'
const ROOT = import.meta.dirname
const OUT = path.join(ROOT, 'screenshots')
const VIDEO = path.join(ROOT, 'video')
fs.mkdirSync(OUT, { recursive: true })
fs.mkdirSync(VIDEO, { recursive: true })

const wait = (ms) => new Promise((r) => setTimeout(r, ms))
const log = (...a) => console.log('[capture]', ...a)

const browser = await puppeteer.launch({
  executablePath: CHROME,
  headless: true,
  args: [
    '--no-sandbox',
    '--disable-setuid-sandbox',
    '--disable-dev-shm-usage',
    '--window-size=1440,900',
  ],
  defaultViewport: { width: 1440, height: 900 },
  recordVideo: { dir: VIDEO, size: { width: 1440, height: 900 } },
})

const page = await browser.newPage()
page.on('pageerror', (e) => log('PAGEERROR', e.message))

async function shot(name) {
  await wait(1300)
  const file = path.join(OUT, name + '.png')
  await page.screenshot({ path: file })
  log('shot ->', name + '.png')
}

async function go(hash, waitText) {
  await page.goto(BASE + '/#' + hash, { waitUntil: 'networkidle2' })
  if (waitText) {
    await page
      .waitForFunction((t) => document.body.innerText.includes(t), { timeout: 8000 }, waitText)
      .catch(() => log('warn: text not found ->', waitText))
  }
  await shot(hash.replace(/\//g, '_'))
}

async function login(username, password) {
  await page.goto(BASE + '/#/login', { waitUntil: 'networkidle2' })
  await wait(700)
  await page.type('input[placeholder="用户名"]', username)
  await page.type('input[placeholder="密码"]', password)
  await Promise.all([
    page.waitForFunction(
      () =>
        location.hash.includes('/home') ||
        location.hash.includes('/dashboard') ||
        location.hash.includes('/admin'),
      { timeout: 9000 }
    ),
    page.click('button.login-btn'),
  ])
  await wait(1200)
}

async function customerCreateAppointment() {
  // 用已登录顾客的 token，在页面上下文调用后端 API 造一条可约单（避开历史占用）
  return await page.evaluate(async () => {
    const token = localStorage.getItem('jianai_token')
    const api = (m, p, b) =>
      fetch('http://localhost:8080' + p, {
        method: m,
        headers: {
          'Content-Type': 'application/json',
          Authorization: 'Bearer ' + token,
        },
        body: b ? JSON.stringify(b) : undefined,
      }).then((r) => r.json())
    const today = new Date()
    for (let off = 40; off < 200; off++) {
      const d = new Date(today.getTime() + off * 86400000)
        .toISOString()
        .slice(0, 10)
      const slots = (await api('GET',
        `/api/v1/appointments/available-slots?storeId=1&barberId=1&serviceId=1&date=${d}`)).data?.slots || []
      if (slots.length) {
        const r = await api('POST', '/api/v1/appointments', {
          storeId: 1, barberId: 1, serviceId: 1,
          appointmentDate: d, startTime: slots[0].start,
        })
        return r.code === 200 ? 'created ' + d + ' ' + slots[0].start : 'fail ' + r.message
      }
    }
    return 'no slot'
  })
}

try {
  // ============ 顾客视角 ============
  log('login customer01')
  await login('customer01', 'customer123')
  await go('/customer/home', '门店与技师')
  await go('/customer/book', '预约理发')
  await go('/customer/member', '会员')
  const created = await customerCreateAppointment()
  log('customer create appointment ->', created)
  await go('/customer/my', '我的预约')

  // ============ 管理员视角 ============
  log('login admin')
  await login('admin', 'admin123')
  await go('/admin/dashboard', '经营看板')
  await go('/admin/appointments', '预约管理')
  await go('/admin/queue', '排队叫号')
  await go('/admin/barbers', '技师管理')
  await go('/admin/members', '会员管理')
  await go('/admin/reviews', '技师评价')
  await go('/admin/reports', '经营报表')

  log('done; closing browser to finalize video')
} catch (e) {
  log('ERROR', e.message)
} finally {
  await browser.close()
}
