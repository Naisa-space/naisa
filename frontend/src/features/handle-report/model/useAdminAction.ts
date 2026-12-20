import { ref } from 'vue'

import { adminReasonError, isStaleReportError, reportErrorMessage } from '@/entities/admin'

/**
 * 화면이 reactive로 만들어 조치들에 나눠 주는 잠금.
 * 제거된 컴포넌트의 이벤트는 부모에 닿지 않으므로, v-model 대신 객체를 직접 바꿔 버튼이 사라져도 풀리게 한다.
 */
export interface AdminActionLock {
  busy: boolean
}

/**
 * 사유를 받는 관리자 조치 하나. lock을 화면의 다른 조치와 함께 써서 응답이 올 때까지 무엇도 겹쳐 보내지 않는다.
 * 다른 관리자가 먼저 처리했으면 창을 닫고 stale로 알린다.
 */
export function useAdminAction<T>(
  lock: AdminActionLock,
  send: (reason: string) => Promise<T>,
  done: (result: T) => void,
  stale: (message: string) => void,
) {
  const open = ref(false)
  const reason = ref('')
  const error = ref('')

  function start(): void {
    if (lock.busy) return
    error.value = ''
    open.value = true
  }

  async function submit(): Promise<void> {
    if (lock.busy) return
    error.value = adminReasonError(reason.value)
    if (error.value) return
    lock.busy = true
    try {
      const result = await send(reason.value.trim())
      open.value = false
      reason.value = ''
      done(result)
    } catch (cause) {
      const message = reportErrorMessage(cause)
      if (isStaleReportError(cause)) {
        open.value = false
        stale(message)
      } else {
        error.value = message
        // 창을 닫은 뒤에 실패해도 이유를 볼 수 있게 다시 연다.
        open.value = true
      }
    } finally {
      lock.busy = false
    }
  }

  return { open, reason, error, start, submit }
}
