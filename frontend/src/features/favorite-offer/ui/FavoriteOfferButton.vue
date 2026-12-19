<script setup lang="ts">
import { Heart } from '@lucide/vue'
import { UiButton } from '@naisa/ui'
import { ref } from 'vue'

import { setOfferFavorite } from '@/entities/quote-offer'

/** 관심 견적 켜기·끄기. 본인에게만 보이는 표시이고, 저장에 성공한 뒤에 화면을 바꾼다. */
const props = defineProps<{ projectId: number; requestId: number; offerId: number; companyName: string }>()
const favorite = defineModel<boolean>({ required: true })
const busy = ref(false)
const failed = ref(false)

async function toggle(): Promise<void> {
  if (busy.value) return
  busy.value = true
  failed.value = false
  try {
    favorite.value = (await setOfferFavorite(props.projectId, props.requestId, props.offerId, !favorite.value)).favorite
  } catch {
    failed.value = true
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <span class="inline-flex items-center gap-2">
    <UiButton size="sm" :variant="favorite ? 'secondary' : 'outline'" :loading="busy" loading-text="저장 중…" :aria-pressed="favorite" :aria-label="`${companyName} 관심 견적`" @click="toggle">
      <Heart class="size-4" :fill="favorite ? 'currentColor' : 'none'" aria-hidden="true" /> 관심
    </UiButton>
    <span v-if="failed" role="alert" class="text-xs text-red600-error">저장하지 못했어요. 다시 눌러 주세요.</span>
  </span>
</template>
