import { computed, ref, type Ref, watch } from 'vue'

import { matchErrorMessage } from '../lib/labels'
import { contactOpenStates, type MovingMatch } from './types'

/** 확정된 당사자의 연락처. 공개되는 상태에서만 부르고, 취소가 확정되면 화면에서도 바로 지운다. */
export function useMatchContact<T>(match: Ref<MovingMatch | null>, fetcher: (match: MovingMatch) => Promise<T>) {
  const contact = ref<T | null>(null) as Ref<T | null>
  const contactError = ref('')
  const contactOpen = computed(() => !!match.value && contactOpenStates.includes(match.value.state))
  let generation = 0

  async function loadContact(): Promise<void> {
    const current = ++generation
    contact.value = null
    contactError.value = ''
    if (!match.value || !contactOpen.value) return
    try {
      const loaded = await fetcher(match.value)
      if (current === generation) contact.value = loaded
    } catch (cause) {
      if (current === generation) contactError.value = matchErrorMessage(cause)
    }
  }
  watch([() => match.value?.id, contactOpen], loadContact, { immediate: true })
  return { contact, contactError, contactOpen, loadContact }
}
