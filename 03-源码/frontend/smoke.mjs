// 剪爱 Jian.Ai 前端真实浏览器冒烟脚本
// 用 playwright-core 驱动系统 Chrome，覆盖：登录(顾客/管理员) → 首页渲染 → 预约下单 → 我的预约 → 看板图表
import { chromium } from 'playwright-core'
import { fileURLToPath } from 'url'
import path from 'path'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const BASE = 'http://localhost:5173'

const results = []
async function step(name, fn) {
  try {
    await fn()
    results.push(['PASS', name, ''])
    console.log('✅ PASS  ', name)
  } catch (e) {
    results.push(['FAIL', name, e.message])
    console.log('❌ FAIL  ', name, '::', e.message)
  }
}
const log = (...a) => console.log('   ', ...a)

const browser = await chromium.launch({
  executablePath: CHROME,
  headless: true,
  args: ['--no-sandbox', '--disable-dev-shm-usage']
})
const ctx = await browser.newContext({ viewport: { width: 1366, height: 900 } })
const page = await ctx.newPage()
const consoleErrors = []
page.on('console', (m) => { if (m.type() === 'error') consoleErrors.push(m.text()) })
page.on('pageerror', (e) => consoleErrors.push('PAGEERROR: ' + e.message))

try {
  // 1. 登录页
  await step('打开登录页', async () => {
    await page.goto(BASE + '/#/login', { waitUntil: 'domcontentloaded' })
    await page.waitForSelector('.login-btn', { timeout: 15000 })
    await page.screenshot({ path: path.join(__dirname, 'smoke-1-login.png') })
  })

  // 2. 顾客登录
  await step('顾客登录 customer01', async () => {
    await page.fill('input[placeholder="用户名"]', 'customer01')
    await page.fill('input[placeholder="密码"]', 'customer123')
    await page.click('.login-btn')
    await page.waitForURL('**/#/customer/home', { timeout: 10000 })
    await page.waitForSelector('.el-menu', { timeout: 8000 })
  })

  // 3. 首页（门店/技师）
  await step('首页门店与技师列表渲染', async () => {
    await page.waitForSelector('.el-card', { timeout: 10000 })
    const cards = await page.locator('.el-card').count()
    log('卡片数', cards)
    if (cards < 1) throw new Error('首页无卡片渲染')
    await page.screenshot({ path: path.join(__dirname, 'smoke-2-home.png') })
  })

  // 4. 预约下单（尽量走通真实 UI）
  await step('预约下单流程', async () => {
    await page.goto(BASE + '/#/customer/book', { waitUntil: 'domcontentloaded' })
    await page.waitForSelector('.el-steps', { timeout: 10000 })
    // step0 选门店
    const storeGroup = page.locator('.pick-group').first()
    await storeGroup.locator('.el-radio-button').first().click()
    await page.getByText('下一步', { exact: true }).first().click()
    await page.waitForTimeout(1000) // 等 barbers 加载
    // step1 选项目 + 技师
    const groups = page.locator('.pick-group')
    const svc = groups.nth(1).locator('.el-radio-button').first()
    const bar = groups.nth(2).locator('.el-radio-button').first()
    await svc.click()
    // 技师可能未加载完，重试
    if (await bar.isDisabled().catch(() => true)) {
      await page.waitForTimeout(800)
    }
    await bar.click()
    // 日期：打开面板，选今天
    await page.locator('.el-date-editor').click()
    await page.waitForSelector('.el-date-table', { timeout: 5000 })
    let day = page.locator('.el-date-table td.today, .el-date-table td.current').first()
    if (await day.count() === 0) day = page.locator('.el-date-table td.available').first()
    await day.click()
    await page.waitForTimeout(800)
    await page.getByText('下一步', { exact: true }).first().click()
    // step2 选时段
    await page.waitForSelector('.slot-group', { timeout: 8000 })
    const slot = page.locator('.slot-group .el-radio-button').first()
    const slotCount = await slot.count()
    if (slotCount === 0) {
      log('⚠️ 今日该门店/技师无可用时段（前端空态正常渲染），跳过提交')
      await page.screenshot({ path: path.join(__dirname, 'smoke-3-book.png') })
      return
    }
    await slot.click()
    await page.getByText('下一步', { exact: true }).first().click()
    await page.waitForTimeout(400)
    // step3 确认
    await page.getByText('确认预约', { exact: true }).first().click()
    await page.waitForSelector('.el-message--success', { timeout: 10000 })
    await page.screenshot({ path: path.join(__dirname, 'smoke-3-book.png') })
    log('预约提交成功提示已出现')
  })

  // 5. 我的预约
  await step('我的预约列表渲染', async () => {
    await page.goto(BASE + '/#/customer/my', { waitUntil: 'domcontentloaded' })
    await page.waitForSelector('.el-table, .el-empty', { timeout: 10000 })
    const rows = await page.locator('.el-table__row').count()
    log('我的预约行数', rows)
  })

  // 6. 排队页
  await step('顾客排队页渲染', async () => {
    await page.goto(BASE + '/#/customer/queue', { waitUntil: 'domcontentloaded' })
    await page.waitForSelector('.el-card', { timeout: 10000 })
  })

  // 7. 管理员登录
  await step('管理员登录 admin', async () => {
    await page.goto(BASE + '/#/login', { waitUntil: 'domcontentloaded' })
    await page.waitForSelector('.login-btn', { timeout: 10000 })
    await page.fill('input[placeholder="用户名"]', 'admin')
    await page.fill('input[placeholder="密码"]', 'admin123')
    await page.click('.login-btn')
    await page.waitForURL('**/#/admin/dashboard', { timeout: 10000 })
    await page.waitForSelector('.el-menu', { timeout: 8000 })
  })

  // 8. 经营看板
  await step('经营看板 KPI + ECharts 渲染', async () => {
    await page.waitForSelector('.kpi-value', { timeout: 12000 })
    const kpis = await page.locator('.kpi-value').count()
    log('KPI 卡片数', kpis)
    if (kpis < 1) throw new Error('看板无 KPI')
    await page.waitForSelector('canvas', { timeout: 12000 })
    const canvases = await page.locator('canvas').count()
    log('图表 canvas 数', canvases)
    if (canvases < 1) throw new Error('看板无图表')
    await page.screenshot({ path: path.join(__dirname, 'smoke-4-dashboard.png'), fullPage: true })
  })

  // 9. 预约管理页（管理端）
  await step('管理端预约管理页渲染', async () => {
    await page.goto(BASE + '/#/admin/appointments', { waitUntil: 'domcontentloaded' })
    await page.waitForSelector('.el-table, .el-empty', { timeout: 10000 })
  })
} catch (e) {
  console.log('致命错误:', e.message)
} finally {
  await browser.close()
}

console.log('\n================ 冒烟结果 ================')
let pass = 0, fail = 0
for (const [s, n, m] of results) {
  console.log(`${s}  ${n}${m ? '  (' + m + ')' : ''}`)
  s === 'PASS' ? pass++ : fail++
}
console.log(`\n合计: ${pass} 通过 / ${fail} 失败`)
console.log('控制台错误数:', consoleErrors.length)
if (consoleErrors.length) consoleErrors.slice(0, 10).forEach((e) => console.log('  -', e))
process.exit(fail > 0 ? 1 : 0)
