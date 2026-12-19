<script setup lang="ts">
import { UiAlert, UiButton, UiModal } from '@naisa/ui'
import { ref, useId } from 'vue'

import { offerErrorMessage, type PartnerOffer, withdrawOffer } from '@/entities/quote-offer'

/** 견적 철회. 되돌릴 수 없으므로 확인을 거친다. 이미 철회한 견적이면 서버가 그대로 돌려준다. */
const props = defineProps<{ offerId: number }>()
const emit = defineEmits<{ withdrawn: [offer: PartnerOffer] }>()
const open = ref(false)
const reason = ref('')
const busy = ref(false)
const error = ref('')
const reasonId = useId()

async function withdraw(): Promise<void> {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    const offer = await withdrawOffer(props.offerId, reason.value.trim() || undefined)
    open.value = false
    emit('withdrawn', offer)
  } catch (cause) {
    error.value = offerErrorMessage(cause)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <UiButton variant="dangerline" @click="open = true">견적 철회</UiButton>
  <UiModal v-model:open="open" title="견적 철회" persistent>
    <p class="text-gray700-sub">견적을 철회할까요? 철회하면 되돌릴 수 없고, 이 요청에는 견적을 다시 낼 수 없어요.</p>
    <div class="mt-4 flex flex-col gap-1">
      <label :for="reasonId" class="text-gray700-label">철회 사유 (선택)</label>
      <input :id="reasonId" v-model="reason" class="input-white-base" maxlength="255" />
    </div>
    <UiAlert v-if="error" variant="danger" class="mt-4">{{ error }}</UiAlert>
    <template #actions>
      <UiButton variant="ghost" :disabled="busy" @click="open = false">닫기</UiButton>
      <UiButton variant="danger" :loading="busy" loading-text="철회 중…" @click="withdraw">철회하기</UiButton>
    </template>
  </UiModal>
</template>
