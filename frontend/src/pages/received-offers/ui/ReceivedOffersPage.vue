<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { CurrentMatchNotice, fetchCurrentMatch, type MatchSummary } from '@/entities/moving-match'
import { fetchPartnerOptions, formatDateTime, type PartnerOption } from '@/entities/partner'
import {
  fetchReceivedOffers,
  formatRemaining,
  OfferPriceSummary,
  type OfferState,
  ReceivedOfferCard,
  type ReceivedOfferList,
  type ReceivedOfferSort,
} from '@/entities/quote-offer'
import { type QuoteRequestStatus, quoteStatusLabels } from '@/entities/quote-request'
import { FavoriteOfferButton } from '@/features/favorite-offer'

/** 견적 요청이 받은 업체 견적 */
const props = defineProps<{ id: string; requestId: string }>()
const result = ref<ReceivedOfferList | null>(null)
const match = ref<MatchSummary | null>(null)
const status = ref<'loading' | 'ready' | 'error'>('loading')
const sorts: { value: ReceivedOfferSort; label: string }[] = [
  { value: 'PRICE', label: '낮은 가격순' },
  { value: 'SUBMITTED', label: '최근 제출순' },
  { value: 'RATING', label: '평점순' },
]
const route = useRoute()
/** 정렬 기준은 주소에 두어 상세·비교에서 돌아와도 유지한다. */
const sort = computed({
  get: () => sorts.find((item) => item.value === route.query.sort)?.value ?? 'PRICE',
  set: (value) => void router.replace({ query: { ...route.query, sort: value === 'PRICE' ? undefined : value } }),
})
/** 견적마다의 상태로 나눈다. 순서는 서버가 정한 그대로다. */
const groupInfo: { state: OfferState; title: string; hint: string }[] = [
  { state: 'MATCHED', title: '매칭된 견적', hint: '' },
  { state: 'VALID', title: '유효한 견적', hint: '' },
  { state: 'EXPIRED', title: '기간이 지난 견적', hint: '업체가 정한 유효기간이 지나 이 금액이 보장되지 않아요.' },
  { state: 'CLOSED', title: '마감된 견적', hint: '업체 매칭이 끝나 더 고를 수 없는 견적이에요.' },
  { state: 'WITHDRAWN', title: '철회된 견적', hint: '업체가 거둔 견적이라 비교에 담을 수 없어요.' },
]
const groups = computed(() =>
  groupInfo.map((info) => ({ ...info, offers: shown.value.filter((offer) => offer.state === info.state) }))
    .filter((group) => group.offers.length > 0))

/** 요청의 모집 상태에 따른 안내. 개별 견적의 유효 여부와는 다른 이야기다. */
const emptyTexts: Record<QuoteRequestStatus, { title: string; description: string }> = {
  DRAFT: { title: '아직 게시하지 않은 요청이에요', description: '요청을 게시하면 업체가 견적을 낼 수 있어요.' },
  OPEN: { title: '견적을 기다리고 있어요', description: '업체가 견적을 내면 여기에 보여요. 모집 마감까지 기다려 주세요.' },
  CLOSED: { title: '받은 견적 없이 모집이 끝났어요', description: '견적 요청 상세에서 같은 조건으로 다시 요청할 수 있어요.' },
  MATCHED: { title: '업체가 확정된 요청이에요', description: '매칭이 확정되어 새 견적을 받지 않아요.' },
  CANCELLED: { title: '취소한 요청이에요', description: '취소하기 전에 받은 견적이 없어요.' },
}
const empty = computed(() => emptyTexts[result.value?.requestStatus ?? 'OPEN'])
const closedNotice = computed(() => {
  if (result.value?.requestStatus === 'MATCHED') return '업체 매칭이 확정되어 다른 견적은 마감됐어요.'
  if (result.value?.requestStatus === 'CLOSED') return '견적 모집이 끝나 새 견적은 오지 않아요. 유효기간이 남은 견적은 그대로 유효해요.'
  return result.value?.requestStatus === 'CANCELLED' ? '취소한 요청이에요. 받았던 견적은 기록으로만 남아 있어요.' : ''
})
/** 서버가 한 번에 비교해 주는 최대 개수 */
const MAX_COMPARE = 4
const selected = ref<number[]>([])
const router = useRouter()
const favoritesOnly = ref(false)
const shown = computed(() => (result.value?.offers ?? []).filter((offer) => !favoritesOnly.value || offer.favorite))
const serviceOptions = ref<PartnerOption[]>([])
let generation = 0
// 서비스 이름을 못 읽어도 목록은 코드로 보여 준다.
fetchPartnerOptions().then((options) => { serviceOptions.value = options.serviceOptions }, () => undefined)

async function load(): Promise<void> {
  const current = ++generation
  // 안내용이라 실패해도 목록은 그대로 보여 준다.
  fetchCurrentMatch(Number(props.id)).then((found) => { if (current === generation) match.value = found }, () => undefined)
  status.value = 'loading'
  try {
    const loaded = await fetchReceivedOffers(Number(props.id), Number(props.requestId), sort.value)
    if (current !== generation) return
    result.value = loaded
    selected.value = selected.value.filter((id) => loaded.offers.some((offer) => offer.id === id && offer.state !== 'WITHDRAWN'))
    status.value = 'ready'
  } catch {
    if (current === generation) status.value = 'error'
  }
}
watch(() => [props.id, props.requestId], () => {
  result.value = null
  match.value = null
  selected.value = []
  void load()
}, { immediate: true })
watch(sort, load)
const compare = () =>
  router.push({ path: `/work-spaces/${props.id}/quotes/${props.requestId}/offers/compare`, query: { ids: selected.value.join(',') } })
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
      <CurrentMatchNotice v-if="match" class="mt-6" :match="match" :to="`/work-spaces/${id}/matches/${match.id}`" />
      <UiEmptyState
        v-if="result.offers.length === 0"
        class="card-white-base mt-6 p-10"
        :image="characterClipboard"
        :title="empty.title"
        :description="empty.description"
      />
      <template v-else>
      <UiAlert v-if="closedNotice" variant="warning" class="mt-6" data-testid="request-closed">{{ closedNotice }}</UiAlert>
      <OfferPriceSummary class="mt-6" :stats="result.stats" />
      <div class="mt-4 flex flex-wrap items-center gap-3">
        <UiSegmentedControl v-model="sort" class="mr-auto" label="견적 정렬" :options="sorts" />
        <label class="flex items-center gap-2 text-gray700-psm">
          <input v-model="favoritesOnly" type="checkbox" /> 관심 견적만 보기
        </label>
        <span class="text-gray700-psm" aria-live="polite">{{ selected.length }}개 선택 (2~{{ MAX_COMPARE }}개)</span>
        <UiButton :disabled="selected.length < 2" @click="compare">선택한 견적 비교</UiButton>
      </div>
      <p v-if="sort === 'RATING' && result.offers.every((offer) => offer.company.rating === null)" class="mt-2 text-gray500-small" data-testid="rating-notice">
        아직 평점이 있는 업체가 없어 확정 총액이 낮은 순으로 보여요.
      </p>
      <p v-if="shown.length === 0" class="card-white-base mt-4 p-5 text-gray700-psm">관심 표시한 견적이 없어요.</p>
      <section v-for="group in groups" :key="group.state" class="mt-6" :aria-label="group.title">
        <h2 class="text-black-h3">{{ group.title }} <span class="text-gray500-small">{{ group.offers.length }}개</span></h2>
        <p v-if="group.hint" class="mt-1 text-gray500-small">{{ group.hint }}</p>
        <ul class="mt-3 grid gap-3" :aria-busy="status === 'loading'">
          <li v-for="offer in group.offers" :key="offer.id">
            <ReceivedOfferCard :offer="offer" :to="`/work-spaces/${id}/quotes/${requestId}/offers/${offer.id}`" :service-options="serviceOptions">
              <template #actions>
                <label v-if="offer.state !== 'WITHDRAWN'" class="flex items-center gap-2 text-gray700-psm">
                  <input v-model="selected" type="checkbox" :value="offer.id" :disabled="!selected.includes(offer.id) && selected.length >= MAX_COMPARE" :aria-label="`${offer.company.name} 견적 비교에 담기`" />
                  비교에 담기
                </label>
                <FavoriteOfferButton v-model="offer.favorite" :project-id="Number(id)" :request-id="Number(requestId)" :offer-id="offer.id" :company-name="offer.company.name" />
              </template>
            </ReceivedOfferCard>
          </li>
        </ul>
      </section>
      </template>
    </template>
  </section>
</template>
