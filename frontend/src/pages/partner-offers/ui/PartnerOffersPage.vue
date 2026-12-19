<script setup lang="ts">
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { formatDateTime, usePartnerProfileStore } from '@/entities/partner'
import {
  codeLabel,
  fetchPartnerOffers,
  formatWon,
  type OfferState,
  offerStateBadges,
  offerStateLabels,
  type Page,
  type PartnerOfferSummary,
} from '@/entities/quote-offer'
import { quoteStatusLabels } from '@/entities/quote-request'

/** 우리 업체가 낸 견적. 요청의 모집 상태와 견적 상태를 나눠 보여 준다. */
const route = useRoute()
const router = useRouter()
const store = usePartnerProfileStore()
const result = ref<Page<PartnerOfferSummary> | null>(null)
const status = ref<'loading' | 'ready' | 'error'>('loading')
const page = computed(() => Math.max(0, Number(route.query.page) || 0))
const filters = [
  { value: 'ALL', label: '전체' },
  ...(Object.keys(offerStateLabels) as OfferState[]).map((value) => ({ value, label: offerStateLabels[value] })),
]
const navigate = (query: Record<string, string | undefined>) => router.replace({ query: { ...route.query, ...query } })
const state = computed({
  get: () => (filters.some((filter) => filter.value === route.query.state) ? String(route.query.state) : 'ALL'),
  set: (value) => void navigate({ state: value === 'ALL' ? undefined : value, page: undefined }),
})
let generation = 0

async function load(): Promise<void> {
  const current = ++generation
  status.value = 'loading'
  try {
    const loaded = await fetchPartnerOffers({
      state: state.value === 'ALL' ? undefined : (state.value as OfferState), page: page.value, size: 20,
    })
    if (current !== generation) return
    result.value = loaded
    status.value = 'ready'
  } catch {
    if (current === generation) status.value = 'error'
  }
}
watch(() => route.query, load, { immediate: true })
const region = (code: string) => codeLabel(store.options?.regions, code)
</script>

<template>
  <section aria-labelledby="partner-offers-title">
    <h1 id="partner-offers-title" class="text-black-h1">견적 관리</h1>
    <p class="mt-2 text-gray700-sub">제출한 견적을 확인하고, 모집 중인 요청의 견적은 고칠 수 있어요.</p>
    <UiSegmentedControl v-model="state" class="mt-6" label="견적 상태" :options="filters" />

    <UiAlert v-if="status === 'error'" variant="danger" class="mt-6">
      견적 목록을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!result" class="mt-6 h-64" />
    <template v-else>
      <p class="mt-6 text-gray500-small" aria-live="polite">총 {{ result.totalElements }}건</p>
      <UiEmptyState
        v-if="result.content.length === 0"
        class="card-white-base mt-2 p-10"
        :image="characterClipboard"
        :title="state === 'ALL' ? '아직 제출한 견적이 없어요' : '해당 상태의 견적이 없어요'"
        description="신규 견적 요청에서 견적을 낼 수 있어요."
      />
      <ul v-else class="mt-2 grid gap-3" :aria-busy="status === 'loading'">
        <li v-for="offer in result.content" :key="offer.id">
          <RouterLink :to="`/partner/console/offers/${offer.id}`" class="card-white-base block p-5 hover:bg-gray100">
            <span class="flex flex-wrap items-baseline justify-between gap-2">
              <strong class="text-black-h4">{{ region(offer.request.fromRegion) }} → {{ region(offer.request.toRegion) }}</strong>
              <strong class="text-black-h4">{{ formatWon(offer.totalWon) }}</strong>
            </span>
            <span class="mt-2 flex flex-wrap items-center gap-2 text-gray700-psm">
              <UiBadge :variant="offerStateBadges[offer.state]">견적 {{ offerStateLabels[offer.state] }}</UiBadge>
              <UiBadge>요청 {{ quoteStatusLabels[offer.request.status] }}</UiBadge>
              이사일 {{ offer.request.moveDate }} · 요청 #{{ offer.request.id }}
            </span>
            <span class="mt-1 block text-gray500-small">
              제출 {{ formatDateTime(offer.submittedAt) }} · 유효 {{ formatDateTime(offer.validUntil) }}까지
            </span>
          </RouterLink>
        </li>
      </ul>
      <nav v-if="result.totalPages > 1" class="mt-4 flex items-center justify-center gap-3" aria-label="견적 목록 페이지">
        <UiButton size="sm" variant="outline" :disabled="page === 0" @click="navigate({ page: String(page - 1) })">이전</UiButton>
        <span class="text-gray700-psm">{{ page + 1 }} / {{ result.totalPages }}</span>
        <UiButton size="sm" variant="outline" :disabled="page + 1 >= result.totalPages" @click="navigate({ page: String(page + 1) })">다음</UiButton>
      </nav>
    </template>
  </section>
</template>
