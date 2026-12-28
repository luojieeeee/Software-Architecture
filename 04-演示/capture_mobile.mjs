// 剪爱 Jian.Ai —— 移动端（iPhone 视口）顾客业务闭环截图
// 证明：顾客在手机(375×812)上可导航、预约、支付、评价
import puppeteer from 'puppeteer-core'
import path from 'path'
import fs from 'fs'

const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const BASE = process.env.MOBILE_BASE || 'http://localhost:5173'
const ROOT = import.meta.dirname
const OUT = path.join(ROOT, 'screenshots')
fs.mkdirSync(OUT, { recursive: true })

const wait = (ms) => new Promise((r) => setTimeout(r, ms))
const log = (...a) => console.log('[mobile-capture]', ...a)

const browser = await puppeteer.launch({
  executablePath: CHROME,
  headless: true,
  args: ['--no-sandbox', '--disable-setuid-sandbox', '--disable-dev-shm-usage'],
})
const page = await browser.newPage()
// iPhone 视口：移动端、可触摸
await page.setViewport({ width: 375, height: 812, isMobile: true, hasTouch: true, deviceScaleFactor: 2 })
page.on('pageerror', (e) => log('PAGEERROR', e.message))

async function shot(name) {
  await wait(1200)
  const file = path.join(OUT, name + '.png')
  await page.screenshot({ path: file })
  log('shot ->', name + '.png')
}
async function go(hash, waitText) {
  await page.goto(BASE + '/#' + hash, { waitUntil: 'networkidle2' })
  if (waitText)
    await page
      .waitForFunction((t) => document.body.innerText.includes(t), { timeout: 8000 }, waitText)
      .catch(() => log('warn: text not found ->', waitText))
  await shot('mobile_' + hash.replace(/\//g, '_'))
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
      { timeout: 15000 }
    ),
    page.click('button.login-btn'),
  ])
  await wait(1200)
}
async function customerCreateAppointment() {
  return await page.evaluate(async () => {
    const token = localStorage.getItem('jianai_token')
    const api = (m, p, b) =>
      fetch(p, {
        method: m,
        headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token },
        body: b ? JSON.stringify(b) : undefined,
      }).then((r) => r.json())
    for (let off = 40; off < 200; off++) {
      const d = new Date(Date.now() + off * 86400000).toISOString().slice(0, 10)
      const slots =
        (await api('GET',
          `/api/v1/appointments/available-slots?storeId=1&barberId=1&serviceId=1&date=${d}`)).data?.slots || []
      if (slots.length) {
        const r = await api('POST', '/api/v1/appointments', {
          storeId: 1, barberId: 1, serviceId: 1, appointmentDate: d, startTime: slots[0].start,
        })
        return r.code === 200 ? 'created ' + d + ' ' + slots[0].start : 'fail ' + r.message
      }
    }
    return 'no slot'
  })
}
const clickBtnByText = (txt) =>
  page.evaluate((t) => {
    const btn = [...document.querySelectorAll('button')].find(
      (b) => b.innerText.includes(t) && b.offsetParent !== null
    )
    if (btn) { btn.click(); return true }
    return false
  }, txt)
const clickMessageBoxConfirm = () =>
  page.evaluate(() => {
    const btn = [...document.querySelectorAll('.el-message-box__btns button')].find((b) =>
      b.innerText.includes('确认支付'))
    if (btn) { btn.click(); return true }
    return false
  })

try {
  log('login customer01 (mobile)')
  await login('customer01', 'customer123')
  await go('/customer/home', '门店与技师')
  await go('/customer/book', '预约理发')
  const created = await customerCreateAppointment()
  log('create appointment ->', created)
  await go('/customer/my', '我的预约')
  await wait(800)
  // 直接截取含「支付」按钮的卡片元素（只查可见卡片），证明手机上按钮可见可点
  const card = await page.evaluateHandle(() => {
    const cards = [...document.querySelectorAll('.appt-card')]
    for (const c of cards) {
      if ([...c.querySelectorAll('button')].some((b) => b.innerText.includes('支付') && b.offsetParent !== null)) return c
    }
    return null
  })
  if (card && card.asElement()) {
    await card.asElement().screenshot({ path: path.join(OUT, 'mobile_my_card_with_buttons.png') })
    log('shot card with 支付 button')
  } else {
    log('warn: 未找到含支付按钮的卡片')
  }
  await wait(400)

  // 在「我的预约」里点支付（验证移动端可支付 + 弹窗响应式）
  const paid = await clickBtnByText('支付')
  log('click 支付 ->', paid)
  await wait(900)
  await shot('mobile_my_pay_dialog')
  // 确认支付
  await clickMessageBoxConfirm()
  await wait(1000)
  // 关掉成功提示可能残留，回到我的预约
  await go('/customer/my', '我的预约')
  await wait(600)

  // 点评价（验证移动端可评价 + 弹窗响应式）
  const reviewed = await clickBtnByText('评价')
  log('click 评价 ->', reviewed)
  await wait(900)
  await shot('mobile_my_review_dialog')

  log('done')
} catch (e) {
  log('ERROR', e.message)
} finally {
  await browser.close()
}
