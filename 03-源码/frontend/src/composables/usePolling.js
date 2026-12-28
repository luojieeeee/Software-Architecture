import { onMounted, onUnmounted } from 'vue'

export function usePolling(refresh, interval = 3000) {
  let timer
  let running = false

  async function poll() {
    if (running || document.hidden) return
    running = true
    try {
      await refresh()
    } catch {
      // The next poll retries transient failures.
    } finally {
      running = false
    }
  }

  onMounted(() => {
    poll()
    timer = setInterval(poll, interval)
    document.addEventListener('visibilitychange', poll)
  })
  onUnmounted(() => {
    clearInterval(timer)
    document.removeEventListener('visibilitychange', poll)
  })
}
