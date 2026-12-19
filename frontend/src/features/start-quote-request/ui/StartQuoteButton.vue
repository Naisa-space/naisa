<script setup lang="ts">
import { FilePlus2 } from '@lucide/vue'
import { UiAlert, UiButton } from '@naisa/ui'
import { ref } from 'vue'

import { quoteErrorMessage, type QuoteRequest, startQuoteRequest } from '@/entities/quote-request'

/**
 * 견적 요청 작성을 시작한다. 같은 키로 다시 보내면 서버가 처음 만든 요청을 돌려주므로,
 * 성공할 때까지 키를 기억해 두어 재시도·중복 클릭에도 요청이 하나만 생긴다.
 */
const { projectId } = defineProps<{ projectId: number }>()
const emit = defineEmits<{ started: [request: QuoteRequest] }>()
const busy = ref(false)
const error = ref('')
const storageKey = `naisa.quote-create-key.${projectId}`

function createKey(): string {
  try {
    const saved = sessionStorage.getItem(storageKey)
    if (saved) return saved
    const key = crypto.randomUUID()
    sessionStorage.setItem(storageKey, key)
    return key
  } catch {
    return crypto.randomUUID()
  }
}

async function start(): Promise<void> {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    const request = await startQuoteRequest(projectId, createKey())
    try { sessionStorage.removeItem(storageKey) } catch { /* 저장소를 못 써도 무시 */ }
    emit('started', request)
  } catch (cause) {
    error.value = quoteErrorMessage(cause)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="grid gap-3">
    <UiButton size="lg" :loading="busy" loading-text="준비 중…" @click="start">
      <FilePlus2 class="size-4" aria-hidden="true" />
      견적 요청 작성하기
    </UiButton>
    <UiAlert v-if="error" variant="danger">{{ error }}</UiAlert>
  </div>
</template>
