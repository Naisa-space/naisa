<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { ref, watch } from 'vue'

import { formatDateTime, usePartnerProfileStore } from '@/entities/partner'
import {
  codeLabel,
  fetchPartnerOffer,
  fetchPartnerOfferRevisions,
  formatWon,
  offerErrorMessage,
  offerStateBadges,
  offerStateLabels,
  OfferTermsList,
  type PartnerOffer,
  type PartnerOfferRevision,
} from '@/entities/quote-offer'
import { quoteStatusLabels } from '@/entities/quote-request'
import { WithdrawOfferButton } from '@/features/withdraw-quote-offer'

/** 낸 견적의 현재 내용과 변경 이력 */
const props = defineProps<{ offerId: string }>()
const store = usePartnerProfileStore()
const offer = ref<PartnerOffer | null>(null)
const revisions = ref<PartnerOfferRevision[]>([])
const error = ref('')
const changeLabels: Record<PartnerOfferRevision['changeType'], string> = { SUBMITTED: '제출', UPDATED: '수정', WITHDRAWN: '철회' }
let generation = 0

async function load(): Promise<void> {
  const current = ++generation
  error.value = ''
  try {
    const id = Number(props.offerId)
    const [nextOffer, nextRevisions] = await Promise.all([fetchPartnerOffer(id), fetchPartnerOfferRevisions(id)])
    if (current !== generation) return
    offer.value = nextOffer
    revisions.value = nextRevisions
  } catch (cause) {
    if (current === generation) error.value = offerErrorMessage(cause)
  }
}
watch(() => props.offerId, () => {
  offer.value = null
  void load()
}, { immediate: true })
</script>

<template>
  <section aria-labelledby="partner-offer-title">
    <RouterLink to="/partner/console/offers" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 견적 관리
    </RouterLink>
    <UiAlert v-if="error" variant="danger" class="mt-6">
      {{ error }}
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!offer" class="mt-6 h-96" />
    <template v-else>
      <header class="mt-4 flex flex-wrap items-center gap-3">
        <h1 id="partner-offer-title" class="text-black-h1">제출한 견적</h1>
        <UiBadge :variant="offerStateBadges[offer.state]" data-testid="offer-state">견적 {{ offerStateLabels[offer.state] }}</UiBadge>
        <UiBadge>요청 {{ quoteStatusLabels[offer.request.status] }}</UiBadge>
      </header>
      <p class="mt-2 text-gray700-sub">
        {{ codeLabel(store.options?.regions, offer.request.fromRegion) }} → {{ codeLabel(store.options?.regions, offer.request.toRegion) }} ·
        이사일 {{ offer.request.moveDate }} · 모집 마감 {{ formatDateTime(offer.request.closesAt) }}
      </p>
      <UiAlert v-if="offer.state === 'WITHDRAWN'" variant="warning" class="mt-4">
        {{ formatDateTime(offer.withdrawnAt) }}에 철회한 견적이에요.<template v-if="offer.withdrawReason"> 사유: {{ offer.withdrawReason }}</template>
      </UiAlert>
      <UiAlert v-else-if="offer.state === 'CLOSED'" variant="warning" class="mt-4">업체 매칭이 끝나 마감된 견적이에요.</UiAlert>
      <UiAlert v-else-if="offer.state === 'EXPIRED'" variant="warning" class="mt-4">
        유효기간이 지난 견적이에요.<template v-if="offer.editable"> 모집이 끝나기 전에 유효기간을 고치면 다시 유효해져요.</template>
      </UiAlert>

      <section class="card-white-base mt-4 p-5" aria-label="견적 내용">
        <OfferTermsList :terms="offer" :service-options="store.options?.serviceOptions" />
      </section>

      <div v-if="offer.editable || offer.withdrawable" class="mt-4 flex flex-wrap justify-end gap-2">
        <WithdrawOfferButton v-if="offer.withdrawable" :offer-id="offer.id" @withdrawn="load" />
        <RouterLink v-if="offer.editable" :to="`/partner/console/offers/${offer.id}/edit`" class="btn btn-md btn-evergreen-primary">견적 수정</RouterLink>
      </div>

      <section class="card-white-base mt-4 p-5" aria-labelledby="offer-history-title">
        <h2 id="offer-history-title" class="text-black-h3">변경 이력</h2>
        <ol class="mt-3 grid gap-2 text-gray700-psm" data-testid="offer-history">
          <li v-for="item in revisions" :key="item.revision" class="flex flex-wrap justify-between gap-2">
            <span>{{ item.revision }}차 · {{ changeLabels[item.changeType] }} · {{ formatDateTime(item.createdAt) }}</span>
            <span>{{ formatWon(item.totalWon) }}</span>
          </li>
        </ol>
      </section>
    </template>
  </section>
</template>
