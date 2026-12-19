<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, watch } from 'vue'

import { fetchPartnerMatch, matchEndTexts, MatchHistory, matchStateBadges, matchStateLabels, useMatch } from '@/entities/moving-match'
import { formatDateTime, usePartnerProfileStore } from '@/entities/partner'
import { formatRemaining, OfferTermsList } from '@/entities/quote-offer'
import { MatchActions } from '@/features/process-match'
import { ReadOnlyLayoutViewer } from '@/widgets/layout-canvas'
import { PartnerRequestSummaryCard } from '@/widgets/partner-request-summary'
import { QuoteAttachments } from '@/widgets/quote-attachments'

/** 업체가 보는 매칭 상세. 고객 연락처와 상세 주소는 확정된 뒤에만 따로 불러온다. */
const props = defineProps<{ matchId: string }>()
const store = usePartnerProfileStore()
const { match, error, notice, load, changed, stale, reset } = useMatch(() => fetchPartnerMatch(Number(props.matchId)))
watch(() => props.matchId, reset, { immediate: true })
const ended = computed(() => match.value?.closeReason && matchEndTexts[match.value.closeReason])
</script>

<template>
  <section aria-labelledby="partner-match-title">
    <RouterLink to="/partner/console/matches" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 받은 매칭 요청
    </RouterLink>
    <UiAlert v-if="error" variant="danger" class="mt-6">
      {{ error }}
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!match" class="mt-6 h-96" />
    <template v-else>
      <header class="mt-4 flex flex-wrap items-center gap-3">
        <h1 id="partner-match-title" class="text-black-h1">매칭 #{{ match.id }}</h1>
        <UiBadge :variant="matchStateBadges[match.state]" data-testid="match-state" aria-live="polite">{{ matchStateLabels[match.state] }}</UiBadge>
      </header>
      <p class="mt-2 text-gray700-sub">고객 선택 {{ formatDateTime(match.selectedAt) }} · 견적 요청 #{{ match.requestId }}</p>
      <UiAlert v-if="notice" variant="warning" class="mt-4" data-testid="stale-notice">{{ notice }}</UiAlert>

      <section v-if="match.state === 'PENDING'" class="card-white-base mt-4 p-5" aria-labelledby="match-answer-title">
        <h2 id="match-answer-title" class="text-black-h3">고객이 수락을 기다리고 있어요</h2>
        <p class="mt-2 text-gray700-psm">
          답변 기한 {{ formatDateTime(match.offer.validUntil) }} <strong class="text-evergreen">{{ formatRemaining(match.offer.validUntil) }}</strong>
        </p>
        <p class="mt-1 text-gray500-small">고객 연락처와 상세 주소는 수락해 매칭이 확정된 뒤에 공개돼요.</p>
      </section>
      <UiAlert v-else-if="ended" variant="warning" class="mt-4" data-testid="match-ended">
        {{ ended }}<template v-if="match.rejectReason"> 사유: {{ match.rejectReason }}</template>
      </UiAlert>
      <MatchActions class="mt-4" :match="match" @changed="changed" @stale="stale" />

      <section class="card-white-base mt-4 p-5" aria-labelledby="match-offer-title">
        <h2 id="match-offer-title" class="text-black-h3">고객이 고른 견적</h2>
        <p class="mt-1 text-gray500-small">고객이 선택할 때의 {{ match.offer.revision }}차 견적이에요. 이후에 고친 내용은 반영되지 않아요.</p>
        <OfferTermsList class="mt-4" :terms="match.offer" :service-options="store.options?.serviceOptions" />
      </section>
      <section class="card-white-base mt-4 p-5" aria-labelledby="match-move-title">
        <h2 id="match-move-title" class="text-black-h3">이사 조건</h2>
        <PartnerRequestSummaryCard class="mt-4" :request="match.move" :options="store.options" />
      </section>
      <QuoteAttachments v-if="match.state === 'PENDING'" class="mt-4" :request-id="match.requestId">
        <template #layout="{ page }"><ReadOnlyLayoutViewer :key="page.id" :page="page" /></template>
      </QuoteAttachments>
      <MatchHistory class="mt-4" :history="match.history" />
    </template>
  </section>
</template>
