<script setup lang="ts">
import { RotateCcw, XCircle } from '@lucide/vue'
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { computed, ref, useId } from 'vue'

import {
  cancelQuoteRequest,
  quoteErrorMessage,
  type QuoteRequest,
  reRequestQuote,
} from '@/entities/quote-request'

/**
 * 서버 상태에 따른 취소·재요청. 취소는 작성 중·모집 중·마감 요청, 재요청은 마감·취소 요청에서만 보인다.
 * 재요청 키는 성공할 때까지 기억해 다시 눌러도 새 요청이 하나만 생긴다. 권한(OWNER)은 서버가 확인한다.
 */
const props = defineProps<{ projectId: number; request: QuoteRequest }>()
const emit = defineEmits<{ cancelled: [request: QuoteRequest]; reRequested: [request: QuoteRequest] }>()
const confirming = ref(false)
const reason = ref('')
const busy = ref(false)
const error = ref('')
const reasonId = useId()
const canCancel = computed(() => ['DRAFT', 'OPEN', 'CLOSED'].includes(props.request.status))
const canReRequest = computed(() => ['CLOSED', 'CANCELLED'].includes(props.request.status))
const keyName = computed(() => `naisa.quote-rerequest-key.${props.request.id}`)

async function cancel(): Promise<void> {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    const cancelled = await cancelQuoteRequest(props.projectId, props.request.id, reason.value.trim() || undefined)
    confirming.value = false
    emit('cancelled', cancelled)
  } catch (cause) {
    error.value = quoteErrorMessage(cause)
  } finally {
    busy.value = false
  }
}

function reKey(): string {
  try {
    const saved = sessionStorage.getItem(keyName.value)
    if (saved) return saved
    const key = crypto.randomUUID()
    sessionStorage.setItem(keyName.value, key)
    return key
  } catch {
    return crypto.randomUUID()
  }
}

async function reRequest(): Promise<void> {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    const next = await reRequestQuote(props.projectId, props.request.id, reKey())
    try { sessionStorage.removeItem(keyName.value) } catch { /* 무시 */ }
    emit('reRequested', next)
  } catch (cause) {
    error.value = quoteErrorMessage(cause)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div v-if="canCancel || canReRequest" class="mt-4 grid gap-2">
    <div class="flex flex-wrap gap-2">
      <UiButton v-if="canReRequest" :loading="busy" loading-text="만드는 중…" @click="reRequest">
        <RotateCcw class="size-4" aria-hidden="true" /> 같은 조건으로 다시 요청
      </UiButton>
      <UiButton v-if="canCancel" variant="dangerline" @click="confirming = true">
        <XCircle class="size-4" aria-hidden="true" /> 요청 취소
      </UiButton>
    </div>
    <p v-if="canReRequest" class="text-gray500-small">이전 요청은 기록으로 남고, 조건을 복사한 새 요청을 작성해요.</p>
    <UiAlert v-if="error && !confirming" variant="danger">{{ error }}</UiAlert>

    <UiModal v-model:open="confirming" title="견적 요청 취소">
      <p class="text-gray700-sub">이 견적 요청을 취소할까요? 취소한 요청은 기록으로 남고, 같은 조건으로 다시 요청할 수 있어요.</p>
      <div class="mt-4 flex flex-col gap-1">
        <label :for="reasonId" class="text-gray700-label">취소 사유 (선택)</label>
        <input :id="reasonId" v-model="reason" class="input-white-base" maxlength="255" />
      </div>
      <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
      <template #actions>
        <UiButton variant="ghost" :disabled="busy" @click="confirming = false">닫기</UiButton>
        <UiButton variant="danger" :loading="busy" loading-text="취소 중…" @click="cancel">취소하기</UiButton>
      </template>
    </UiModal>
  </div>
</template>
