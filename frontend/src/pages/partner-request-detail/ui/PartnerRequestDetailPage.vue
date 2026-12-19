<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import { formatDateTime, usePartnerProfileStore } from '@/entities/partner'
import {
  fetchPartnerRequest,
  formatRemaining,
  offerErrorMessage,
  offerStateBadges,
  offerStateLabels,
  type PartnerRequestDetail,
} from '@/entities/quote-offer'
import { quoteStatusLabels } from '@/entities/quote-request'
import { ReadOnlyLayoutViewer } from '@/widgets/layout-canvas'
import { PartnerRequestSummaryCard } from '@/widgets/partner-request-summary'
import { QuoteAttachments } from '@/widgets/quote-attachments'

/** 업체용 요청 상세. 모집 상태·마감과 내 견적 상태를 따로 보여 준다. */
const props = defineProps<{ requestId: string }>()
const store = usePartnerProfileStore()
const request = ref<PartnerRequestDetail | null>(null)
const error = ref('')
let generation = 0

async function load(): Promise<void> {
  const current = ++generation
  error.value = ''
  request.value = null
  try {
    const loaded = await fetchPartnerRequest(Number(props.requestId))
    if (current === generation) request.value = loaded
  } catch (cause) {
    if (current === generation) error.value = offerErrorMessage(cause)
  }
}
watch(() => props.requestId, load, { immediate: true })
const open = computed(() => request.value?.status === 'OPEN')
</script>

<template>
  <section aria-labelledby="partner-request-title">
    <RouterLink to="/partner/console/requests" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 신규 견적 요청
    </RouterLink>
    <UiAlert v-if="error" variant="danger" class="mt-6">
      {{ error }}
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!request" class="mt-6 h-80" />
    <template v-else>
      <header class="mt-4 flex flex-wrap items-center gap-3">
        <h1 id="partner-request-title" class="text-black-h1">견적 요청 #{{ request.id }}</h1>
        <UiBadge :variant="open ? 'confirmed' : 'neutral'">{{ quoteStatusLabels[request.status] }}</UiBadge>
      </header>
      <section class="card-white-base mt-4 flex flex-wrap items-center justify-between gap-4 p-5" aria-label="모집 상태">
        <div class="text-gray700-psm">
          <p>
            모집 마감 {{ formatDateTime(request.closesAt) }}
            <strong v-if="open" class="text-evergreen">{{ formatRemaining(request.closesAt) }}</strong>
          </p>
          <p v-if="request.myOffer" class="mt-1">
            내 견적 <UiBadge :variant="offerStateBadges[request.myOffer.state]">{{ offerStateLabels[request.myOffer.state] }}</UiBadge>
          </p>
        </div>
        <RouterLink v-if="request.myOffer" :to="`/partner/console/offers/${request.myOffer.id}`" class="btn btn-md btn-evergreen-primary">내 견적 보기</RouterLink>
        <RouterLink v-else-if="open" :to="`/partner/console/requests/${request.id}/offer`" class="btn btn-md btn-evergreen-primary">견적 작성하기</RouterLink>
      </section>
      <section class="card-white-base mt-4 p-5" aria-labelledby="request-conditions-title">
        <h2 id="request-conditions-title" class="text-black-h3">이사 조건</h2>
        <PartnerRequestSummaryCard class="mt-4" :request="request" :options="store.options" />
        <p class="mt-4 text-gray500-small">상세 주소와 연락처는 업체가 확정된 뒤에 공개돼요.</p>
      </section>
      <QuoteAttachments class="mt-4" :request-id="request.id">
        <template #layout="{ page }"><ReadOnlyLayoutViewer :key="page.id" :page="page" /></template>
      </QuoteAttachments>
    </template>
  </section>
</template>
