import { shallowRef } from 'vue'

export interface ConfirmOptions {
  title: string
  message?: string
  /** 기본 '확인' */
  confirmLabel?: string
  /** 기본 '취소' */
  cancelLabel?: string
  /** 지우기·끄기처럼 되돌리기 어려운 동작이면 빨간 버튼 */
  danger?: boolean
}

interface PendingConfirm extends ConfirmOptions {
  resolve: (confirmed: boolean) => void
}

/** 지금 떠 있는 확인창. ConfirmHost가 그린다. */
export const pendingConfirm = shallowRef<PendingConfirm>()

/**
 * 브라우저 기본 window.confirm 대신 앱 확인창을 띄운다. 확인하면 true, 취소·닫기면 false.
 * 앱 맨 위(App.vue)에 ConfirmHost가 있어야 보인다. 새 확인창이 뜨면 앞의 것은 취소로 끝난다.
 */
export function confirmAction(options: ConfirmOptions): Promise<boolean> {
  pendingConfirm.value?.resolve(false)
  return new Promise((resolve) => {
    pendingConfirm.value = { ...options, resolve }
  })
}

export function settleConfirm(confirmed: boolean) {
  const current = pendingConfirm.value
  if (!current) return
  pendingConfirm.value = undefined
  current.resolve(confirmed)
}
