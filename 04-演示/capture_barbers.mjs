// 单独重截「技师管理」页（管理端列表改造后：含休息 / 离职技师）
import puppeteer from 'puppeteer-core'
import path from 'path'
import fs from 'fs'

const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const BASE = 'http://localhost:5173'
const ROOT = import.meta.dirname
const OUT = path.join(ROOT, 'screenshots')
fs.mkdirSync(OUT, { recursive: true })

const wait = (ms) => new Promise((r) => setTimeout(r, ms))
const log = (...a) => console.log('[capture-barbers]', ...a)

const browser = await puppeteer.launch({
  executablePath: CHROME,
  headless: true,
  args: ['--no-sandbox', '--disable-setuid-sandbox', '--disable-dev-shm-usage', '--window-size=1440,900'],
  defaultViewport: { width: 1440, height: 900 },
})
const page = await browser.newPage()
page.on('pageerror', (e) => log('PAGEERROR', e.message))

async function shot(name) {
  await wait(1200)
  await page.screenshot({ path: path.join(OUT, name + '.png') })
  log('shot ->', name + '.png')
}

try {
  await page.goto(BASE + '/#/login', { waitUntil: 'networkidle2' })
  await wait(700)
  await page.type('input[placeholder="用户名"]', 'admin')
  await page.type('input[placeholder="密码"]', 'admin123')
  await Promise.all([
    page.waitForFunction(() => location.hash.includes('/admin'), { timeout: 9000 }),
    page.click('button.login-btn'),
  ])
  await wait(1200)

  // 1) 全量列表（含在岗 + 休息）
  await page.goto(BASE + '/#/admin/barbers', { waitUntil: 'networkidle2' })
  await page.waitForFunction(() => document.body.innerText.includes('技师管理'), { timeout: 8000 }).catch(() => {})
  await shot('_admin_barbers')

  // 2) 只筛「休息（已下班）」——证明下班技师信息仍在且可重新排班
  await page.evaluate(() => {
    const el = [...document.querySelectorAll('.el-select')][1]
    el?.click()
  })
  await wait(600)
  await page.evaluate(() => {
    const items = [...document.querySelectorAll('.el-select-dropdown__item')]
    const t = items.find((i) => i.textContent.includes('休息'))
    t?.click()
  })
  await wait(1500)
  await shot('_admin_barbers_offduty')

  log('done')
} catch (e) {
  log('ERROR', e.message)
} finally {
  await browser.close()
}
