import { computed, watch } from 'vue'

import { useNotificationStore } from '@/entities/notification'
import { useAuthStore } from '@/entities/user'

/** 로그인한 회원이 바뀔 때마다 알림을 비우고 미확인 개수를 서버에서 새로 읽는다. 앱에서 한 번만 부른다. */
export function useNotificationSync(): void {
  const auth = useAuthStore()
  const store = useNotificationStore()
  const userId = computed(() => (auth.user?.signupCompleted ? auth.user.id : null))

  watch(userId, (id) => {
    store.reset()
    if (id !== null) void store.refreshCount()
  }, { immediate: true })
}
