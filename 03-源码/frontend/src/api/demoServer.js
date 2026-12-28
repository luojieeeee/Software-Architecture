export const isCustomerApk = import.meta.env.VITE_CUSTOMER_APK === 'true'

const STORAGE_KEY = 'jianai_demo_server'

export function getDemoServer() {
  return localStorage.getItem(STORAGE_KEY) || ''
}

export function saveDemoServer(address) {
  let server
  try {
    server = new URL(address.trim())
  } catch {
    throw new Error('请输入电脑后端地址，例如 http://192.168.1.10:8080')
  }

  if (server.pathname !== '/' || server.search || server.hash || server.username || server.password) {
    throw new Error('后端地址只填写协议、IP 和端口')
  }

  const octets = server.hostname.split('.')
  const isIpv4 = octets.length === 4 && octets.every((octet) => /^\d{1,3}$/.test(octet))
  const [first, second] = octets.map(Number)
  const isPrivate = isIpv4 && (first === 10 || (first === 192 && second === 168) ||
    (first === 172 && second >= 16 && second <= 31))
  if (!isPrivate || !['http:', 'https:'].includes(server.protocol)) {
    throw new Error('请输入同一 Wi-Fi 下答辩电脑的局域网 IPv4 地址')
  }

  localStorage.setItem(STORAGE_KEY, server.origin)
}
