import { computed, onScopeDispose, ref, watch } from 'vue'

import { streamNotifications, useNotificationStore } from '@/entities/notification'
import { useAuthStore } from '@/entities/user'
import { ApiClientError } from '@/shared/api'

const RETRY_MS = 1_000
const MAX_RETRY_MS = 30_000

/**
 * 로그인한 회원의 알림을 실시간으로 맞춘다. 앱에서 한 번만 부른다.
 * 연결될 때마다 목록과 미확인 개수를 다시 읽으므로 끊긴 동안 온 알림도 채워진다.
 * 탭마다 연결을 차지하지 않도록 보이지 않는 탭은 끊었다가 다시 보일 때 연결한다.
 */
export function useNotificationSync(): void {
  const auth = useAuthStore()
  const store = useNotificationStore()
  const userId = computed(() => (auth.user?.signupCompleted ? auth.user.id : null))
  const visible = ref(!document.hidden)
  const updateVisibility = () => { visible.value = !document.hidden }
  document.addEventListener('visibilitychange', updateVisibility)
  onScopeDispose(() => document.removeEventListener('visibilitychange', updateVisibility))

  watch(userId, () => store.reset())
  watch([userId, visible], ([id, shown], _previous, onCleanup) => {
    if (id === null || !shown) return
    const controller = new AbortController()
    onCleanup(() => controller.abort())
    void keepConnected(controller.signal)
  }, { immediate: true })

  async function keepConnected(signal: AbortSignal): Promise<void> {
    // 실시간 연결이 안 되는 환경에서도 개수는 보인다.
    void store.refreshCount()
    let failures = 0
    while (!signal.aborted) {
      try {
        await streamNotifications({
          signal,
          onReady: () => {
            failures = 0
            store.catchUp()
          },
          onNotification: store.receive,
        })
      } catch (cause) {
        // 로그인이 끝났으면 다시 연결하지 않는다. 새로 로그인하면 위 watch가 다시 시작한다.
        if (cause instanceof ApiClientError && cause.status === 401) return
        failures += 1
      }
      await wait(Math.min(RETRY_MS * 2 ** failures, MAX_RETRY_MS), signal)
    }
  }
}

/** 기다리는 중에 끊으라는 신호가 오면 바로 끝낸다. */
function wait(ms: number, signal: AbortSignal): Promise<void> {
  return new Promise((resolve) => {
    if (signal.aborted) return resolve()
    const timer = setTimeout(resolve, ms)
    signal.addEventListener('abort', () => {
      clearTimeout(timer)
      resolve()
    }, { once: true })
  })
}
