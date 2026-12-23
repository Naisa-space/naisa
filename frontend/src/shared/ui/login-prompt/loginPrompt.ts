import { shallowRef } from 'vue'

export interface LoginPrompt {
  /** 로그인 뒤 돌아갈 화면 주소 */
  next: string
  /** anonymous: 로그인하지 않음, error: 로그인 상태를 확인하지 못함(서버 연결 실패 등) */
  reason: 'anonymous' | 'error'
}

/** 지금 떠 있는 로그인 안내. LoginPromptHost가 그린다. */
export const loginPrompt = shallowRef<LoginPrompt>()

/** 로그인이 필요한 화면에 들어가려 할 때 로그인 안내 모달을 띄운다. 앱 맨 위(App.vue)에 LoginPromptHost가 있어야 보인다. */
export function requestLogin(next: string, reason: LoginPrompt['reason'] = 'anonymous') {
  loginPrompt.value = { next, reason }
}

export function closeLoginPrompt() {
  loginPrompt.value = undefined
}
