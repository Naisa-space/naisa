<script setup lang="ts">
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import type { PartnerOption } from '@/entities/partner'
import { offerErrorMessage, type OfferInput, OfferTermsList, type PartnerOffer, submitOffer } from '@/entities/quote-offer'
import { ApiClientError } from '@/shared/api'

import { clearSubmitKey, submitKeyFor } from '../model/submitKey'

/**
 * 제출 전 최종 확인. 처리 중에는 다시 누를 수 없고 닫히지도 않는다.
 * 그 사이 마감되거나 이미 낸 견적이 있으면 blocked로 알려 화면이 최신 상태를 다시 읽는다.
 */
const props = defineProps<{ requestId: number; input: OfferInput; serviceOptions: PartnerOption[] }>()
const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ saved: [offer: PartnerOffer]; blocked: [message: string] }>()
const busy = ref(false)
const error = ref('')
const terms = computed(() => {
  const { vehicleSize, vehicleCount, crewCount, ...rest } = props.input
  return { ...rest, transport: { vehicleSize, vehicleCount, crewCount } }
})
const blockingCodes = ['OFFER_DUPLICATE_409', 'OFFER_CLOSED_409', 'QUOTE_STATE_409', 'QUOTE_404']

watch(open, (opened) => {
  if (opened) error.value = ''
  // Esc나 닫기로 처리 중에 닫히면 결과를 놓치므로 다시 연다.
  else if (busy.value) open.value = true
})

async function save(): Promise<void> {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    const saved = await submitOffer(props.requestId, submitKeyFor(props.requestId, JSON.stringify(props.input)), props.input)
    clearSubmitKey(props.requestId)
    busy.value = false
    open.value = false
    emit('saved', saved)
  } catch (cause) {
    busy.value = false
    if (cause instanceof ApiClientError && blockingCodes.includes(cause.code)) {
      open.value = false
      emit('blocked', offerErrorMessage(cause))
    } else {
      error.value = offerErrorMessage(cause)
    }
  }
}
</script>

<template>
  <UiModal v-model:open="open" title="견적 제출 확인" size="wide" persistent>
    <p class="text-gray700-sub">아래 내용으로 견적을 제출할까요? 모집이 끝나기 전까지는 고칠 수 있어요.</p>
    <OfferTermsList class="mt-4" :terms="terms" :service-options="serviceOptions" />
    <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
    <template #actions>
      <UiButton variant="ghost" :disabled="busy" @click="open = false">더 고치기</UiButton>
      <UiButton :loading="busy" loading-text="제출 중…" @click="save">견적 제출하기</UiButton>
    </template>
  </UiModal>
</template>
