import { onScopeDispose, ref } from 'vue'

import { matchErrorMessage } from '../lib/labels'
import type { MovingMatch } from './types'

/** 상대의 답을 기다리는 동안 새로 읽는 간격 */
const POLL_MS = 20_000

/**
 * 매칭 상세와 최신 상태 유지. 상대가 답해야 바뀌는 상태에서는 화면이 보이는 동안 주기적으로,
 * 그 밖에는 화면으로 돌아왔을 때 다시 읽는다. 동작 결과보다 늦게 온 조회는 버린다.
 */
export function useMatch(fetcher: () => Promise<MovingMatch>) {
  const match = ref<MovingMatch | null>(null)
  const error = ref('')
  const notice = ref('')
  let generation = 0

  async function load(): Promise<void> {
    const current = ++generation
    error.value = ''
    try {
      const loaded = await fetcher()
      if (current === generation) match.value = loaded
    } catch (cause) {
      if (current === generation) error.value = matchErrorMessage(cause)
    }
  }
  /** 보고 있던 내용은 두고 뒤에서 다시 읽는다. 실패하면 다음 차례에 다시 시도한다. */
  async function refresh(): Promise<void> {
    if (document.hidden || !match.value) return
    const current = ++generation
    try {
      const loaded = await fetcher()
      if (current === generation) match.value = loaded
    } catch { /* 다음 차례에 다시 읽는다 */ }
  }
  function changed(next: MovingMatch): void {
    generation++
    notice.value = ''
    match.value = next
  }
  /** 다른 곳에서 먼저 바뀌었을 때. 이유를 알리고 최신 상태를 보여 준다. */
  function stale(message: string): void {
    notice.value = message
    void load()
  }
  function reset(): void {
    match.value = null
    notice.value = ''
    void load()
  }

  const timer = window.setInterval(() => {
    if (match.value && ['PENDING', 'CANCEL_PENDING'].includes(match.value.state)) void refresh()
  }, POLL_MS)
  document.addEventListener('visibilitychange', refresh)
  onScopeDispose(() => {
    generation++
    window.clearInterval(timer)
    document.removeEventListener('visibilitychange', refresh)
  })
  return { match, error, notice, load, changed, stale, reset }
}
