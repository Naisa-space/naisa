<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { RatingSummary } from '@/entities/company-review'
import { CurrentMatchNotice, type MovingMatch } from '@/entities/moving-match'
import { fetchPartnerOptions, formatDateTime, type PartnerOption } from '@/entities/partner'
import { fetchReceivedOffer, offerStateBadges, offerStateLabels, OfferTermsList, type ReceivedOffer } from '@/entities/quote-offer'
import { useAuthStore } from '@/entities/user'
import { FavoriteOfferButton } from '@/features/favorite-offer'
import { SelectPartnerButton, useSelectable } from '@/features/select-partner'

/** 받은 견적 상세. 확정 총액의 구성과 조건부 추가 비용을 나눠 보여 준다. */
const props = defineProps<{ id: string; requestId: string; offerId: string }>()
const router = useRouter()
const offer = ref<ReceivedOffer | null>(null)
const serviceOptions = ref<PartnerOption[]>([])
const failed = ref(false)
const notice = ref('')
const auth = useAuthStore()
const { match, load: loadSelectable, selectable } = useSelectable()
let generation = 0
fetchPartnerOptions().then((options) => { serviceOptions.value = options.serviceOptions }, () => undefined)

async function load(): Promise<void> {
  const current = ++generation
  failed.value = false
  offer.value = null
  try {
    const [loaded] = await Promise.all([
      fetchReceivedOffer(Number(props.id), Number(props.requestId), Number(props.offerId)),
      loadSelectable(Number(props.id)),
    ])
    if (current === generation) offer.value = loaded
  } catch {
    if (current === generation) failed.value = true
  }
}
watch(() => [props.id, props.requestId, props.offerId], () => {
  notice.value = ''
  void load()
}, { immediate: true })
const selected = (next: MovingMatch) => router.push(`/work-spaces/${props.id}/matches/${next.id}`)
/** 다른 곳에서 먼저 바뀌었으면 최신 견적과 매칭을 다시 읽어 보여 준다. */
function stale(message: string): void {
  notice.value = message
  void load()
}
</script>

<template>
  <section aria-labelledby="received-offer-title">
    <RouterLink :to="`/work-spaces/${id}/quotes/${requestId}/offers`" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 받은 견적
    </RouterLink>
    <UiAlert v-if="notice" variant="warning" class="mt-4" data-testid="stale-notice">{{ notice }}</UiAlert>
    <UiAlert v-if="failed" variant="danger" class="mt-6">
      견적을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!offer" class="mt-6 h-96" />
    <template v-else>
      <header class="mt-4 flex flex-wrap items-center gap-3">
        <h1 id="received-offer-title" class="text-black-h1">{{ offer.company.name }}</h1>
        <UiBadge :variant="offerStateBadges[offer.state]" data-testid="offer-state">{{ offerStateLabels[offer.state] }}</UiBadge>
        <FavoriteOfferButton v-model="offer.favorite" :project-id="Number(id)" :request-id="Number(requestId)" :offer-id="offer.id" :company-name="offer.company.name" />
      </header>
      <p class="mt-2 text-gray700-sub">
        <RatingSummary :company="offer.company" class="align-middle" /> · 제출 {{ formatDateTime(offer.submittedAt) }}
        <template v-if="offer.updatedAt !== offer.submittedAt && !offer.withdrawnAt"> · 마지막 수정 {{ formatDateTime(offer.updatedAt) }}</template>
        · <RouterLink :to="`/partners/${offer.company.id}`" class="text-evergreen-a">업체 프로필·리뷰</RouterLink>
      </p>
      <UiAlert v-if="offer.state === 'WITHDRAWN'" variant="danger" class="mt-4">업체가 {{ formatDateTime(offer.withdrawnAt) }}에 철회한 견적이에요. 아래 내용은 기록이에요.</UiAlert>
      <UiAlert v-else-if="offer.state === 'EXPIRED'" variant="warning" class="mt-4">유효기간({{ offer.validUntilDate }})이 지난 견적이에요. 이 금액은 보장되지 않아요.</UiAlert>
      <UiAlert v-else-if="offer.state === 'CLOSED'" variant="warning" class="mt-4">업체 매칭이 끝나 마감된 견적이에요.</UiAlert>
      <CurrentMatchNotice v-if="match" class="mt-4" :match="match" :to="`/work-spaces/${id}/matches/${match.id}`" />
      <section class="card-white-base mt-4 p-5" aria-label="견적 내용">
        <OfferTermsList :terms="offer" :service-options="serviceOptions" />
      </section>
      <div v-if="selectable(offer)" class="mt-4 flex justify-end">
        <SelectPartnerButton
          :project-id="Number(id)" :request-id="Number(requestId)" :offer="offer" :default-name="auth.user?.displayName"
          :service-options="serviceOptions" @selected="selected" @stale="stale"
        />
      </div>
    </template>
  </section>
</template>
