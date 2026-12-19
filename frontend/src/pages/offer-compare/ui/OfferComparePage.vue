<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import { fetchPartnerOptions, type PartnerOption } from '@/entities/partner'
import { fetchOfferComparison, OfferCompareTable, type ReceivedOffer } from '@/entities/quote-offer'

/** 고른 견적 비교. 고른 견적은 주소의 ids에 있어 새로고침해도 같은 비교를 본다. */
const props = defineProps<{ id: string; requestId: string }>()
const route = useRoute()
const offers = ref<ReceivedOffer[]>([])
const serviceOptions = ref<PartnerOption[]>([])
const status = ref<'loading' | 'ready' | 'error'>('loading')
const ids = computed(() => [...new Set(String(route.query.ids ?? '').split(',').map(Number).filter((id) => Number.isInteger(id) && id > 0))])
const selectable = computed(() => ids.value.length >= 2 && ids.value.length <= 4)
let generation = 0
fetchPartnerOptions().then((options) => { serviceOptions.value = options.serviceOptions }, () => undefined)

async function load(): Promise<void> {
  const current = ++generation
  if (!selectable.value) return
  status.value = 'loading'
  try {
    const loaded = await fetchOfferComparison(Number(props.id), Number(props.requestId), ids.value)
    if (current !== generation) return
    offers.value = loaded
    status.value = 'ready'
  } catch {
    if (current === generation) status.value = 'error'
  }
}
watch(() => [props.id, props.requestId, route.query.ids], load, { immediate: true })
</script>

<template>
  <section aria-labelledby="offer-compare-title">
    <RouterLink :to="`/work-spaces/${id}/quotes/${requestId}/offers`" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 받은 견적
    </RouterLink>
    <h1 id="offer-compare-title" class="mt-4 text-black-h1">견적 비교</h1>
    <p class="mt-2 text-gray700-sub">확정 총액은 기본 비용, 상세 항목, 확정 추가 비용을 더한 금액이에요. 조건부 추가 비용은 따로 확인해 주세요.</p>
    <UiAlert v-if="!selectable" variant="warning" class="mt-6">받은 견적에서 2~4개를 골라 비교해 주세요.</UiAlert>
    <UiAlert v-else-if="status === 'error'" variant="danger" class="mt-6">
      비교할 견적을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="status === 'loading'" class="mt-6 h-96" />
    <OfferCompareTable v-else class="mt-6" :offers="offers" :service-options="serviceOptions" />
  </section>
</template>
