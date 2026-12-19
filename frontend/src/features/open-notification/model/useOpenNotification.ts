import { ref } from 'vue'
import { useRouter } from 'vue-router'

import { type ServiceNotification, useNotificationStore } from '@/entities/notification'
import { ApiClientError } from '@/shared/api'

import { destinationOf } from '../lib/destination'

const UNAVAILABLE = '지금은 볼 수 없는 알림이에요. 대상이 없어졌거나 볼 수 있는 권한이 바뀌었어요.'
const REQUEST_UNAVAILABLE = '모집이 끝났거나 더는 우리 업체의 대상이 아닌 견적 요청이에요.'

/** 알림을 읽음으로 바꾸고 관련 화면으로 간다. 지금 볼 수 없는 대상이면 이동하지 않고 이유를 알려 준다. */
export function useOpenNotification() {
  const router = useRouter()
  const store = useNotificationStore()
  const openingId = ref<number | null>(null)
  const notice = ref('')

  async function open(notification: ServiceNotification): Promise<void> {
    if (openingId.value !== null) return
    openingId.value = notification.id
    notice.value = ''
    try {
      // 읽음 처리에 실패해도 이동은 막지 않는다. 다음에 목록을 열면 다시 읽지 않음으로 보인다.
      await store.read(notification.id).catch(() => undefined)
      const destination = destinationOf(notification.target)
      notice.value = destination ? await blockedReason(notification, destination.check) : UNAVAILABLE
      if (destination && !notice.value) await router.push(destination.path)
    } finally {
      openingId.value = null
    }
  }

  return { openingId, notice, open }
}

/** 권한이 없거나 대상이 없을 때만 막는다. 통신 오류는 이동한 화면이 다시 시도하게 둔다. */
async function blockedReason({ target }: ServiceNotification, check: () => Promise<unknown>): Promise<string> {
  try {
    await check()
    return ''
  } catch (cause) {
    if (!(cause instanceof ApiClientError) || (cause.status !== 403 && cause.status !== 404)) return ''
    if (cause.code === 'PARTNER_SUSPENDED') return cause.message
    return target.screen === 'PARTNER_REQUEST' ? REQUEST_UNAVAILABLE : UNAVAILABLE
  }
}
