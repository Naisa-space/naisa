<script setup lang="ts">
import { Send } from '@lucide/vue'
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { ref } from 'vue'

import { publishQuoteRequest, quoteErrorMessage, type QuoteRequest } from '@/entities/quote-request'

/**
 * 게시. 확인을 거친 뒤 보내고 처리 중에는 다시 누를 수 없다. 서버도 이미 게시된 요청은 그대로 돌려주므로
 * 중복 게시되지 않는다. 게시하면 조건·이삿짐·배치도가 고정되고 업체 모집이 시작된다.
 */
const props = defineProps<{ projectId: number; request: QuoteRequest }>()
const emit = defineEmits<{ published: [request: QuoteRequest] }>()
const open = ref(false)
const busy = ref(false)
const error = ref('')

async function publish(): Promise<void> {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    const published = await publishQuoteRequest(props.projectId, props.request.id)
    open.value = false
    emit('published', published)
  } catch (cause) {
    error.value = quoteErrorMessage(cause)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <UiButton size="lg" :disabled="request.missing.length > 0" @click="open = true">
    <Send class="size-4" aria-hidden="true" /> 견적 요청 게시하기
  </UiButton>
  <UiModal v-model:open="open" title="견적 요청 게시" persistent>
    <p class="text-gray700-sub">게시하면 업체 모집이 시작되고, 조건·이삿짐·배치도는 지금 내용으로 고정돼 더 고칠 수 없어요.</p>
    <p class="mt-2 text-gray500-small">견적 모집은 최대 72시간, 늦어도 이사 전날 18시에 마감돼요.</p>
    <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
    <template #actions>
      <UiButton variant="ghost" :disabled="busy" @click="open = false">취소</UiButton>
      <UiButton :loading="busy" loading-text="게시 중…" @click="publish">게시하기</UiButton>
    </template>
  </UiModal>
</template>
