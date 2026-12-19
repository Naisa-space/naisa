<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { ref, watch } from 'vue'

import { fetchPartnerOptions, formatDateTime, type PartnerOption } from '@/entities/partner'
import {
  fetchReceivedOffers,
  formatRemaining,
  OfferPriceSummary,
  ReceivedOfferCard,
  type ReceivedOfferList,
} from '@/entities/quote-offer'
import { quoteStatusLabels } from '@/entities/quote-request'

/** 견적 요청이 받은 업체 견적 */
const props = defineProps<{ id: string; requestId: string }>()
const result = ref<ReceivedOfferList | null>(null)
const status = ref<'loading' | 'ready' | 'error'>('loading')
const serviceOptions = ref<PartnerOption[]>([])
let generation = 0
// 서비스 이름을 못 읽어도 목록은 코드로 보여 준다.
fetchPartnerOptions().then((options) => { serviceOptions.value = options.serviceOptions }, () => undefined)

async function load(): Promise<void> {
  const current = ++generation
  status.value = 'loading'
  try {
    const loaded = await fetchReceivedOffers(Number(props.id), Number(props.requestId))
    if (current !== generation) return
    result.value = loaded
    status.value = 'ready'
  } catch {
    if (current === generation) status.value = 'error'
  }
}
watch(() => [props.id, props.requestId], () => {
  result.value = null
  void load()
}, { immediate: true })
</script>

<template>
  <section aria-labelledby="received-offers-title">
    <RouterLink :to="`/work-spaces/${id}/quotes/${requestId}`" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 견적 요청 #{{ requestId }}
    </RouterLink>
    <h1 id="received-offers-title" class="mt-4 text-black-h1">받은 견적</h1>
    <UiAlert v-if="status === 'error'" variant="danger" class="mt-6">
      받은 견적을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!result" class="mt-6 h-64" />
    <template v-else>
      <p class="mt-2 flex flex-wrap items-center gap-2 text-gray700-sub">
        <UiBadge :variant="result.requestStatus === 'OPEN' ? 'confirmed' : 'neutral'" data-testid="request-status">{{ quoteStatusLabels[result.requestStatus] }}</UiBadge>
        <template v-if="result.closesAt">모집 마감 {{ formatDateTime(result.closesAt) }} {{ result.requestStatus === 'OPEN' ? formatRemaining(result.closesAt) : '' }}</template>
      </p>
      <UiEmptyState
        v-if="result.offers.length === 0"
        class="card-white-base mt-6 p-10"
        :image="characterClipboard"
        title="아직 받은 견적이 없어요"
        description="업체가 견적을 내면 여기에 보여요."
      />
      <template v-else>
      <OfferPriceSummary class="mt-6" :stats="result.stats" />
      <ul class="mt-4 grid gap-3" :aria-busy="status === 'loading'">
        <li v-for="offer in result.offers" :key="offer.id">
          <ReceivedOfferCard :offer="offer" :to="`/work-spaces/${id}/quotes/${requestId}/offers/${offer.id}`" :service-options="serviceOptions" />
        </li>
      </ul>
      </template>
    </template>
  </section>
</template>
