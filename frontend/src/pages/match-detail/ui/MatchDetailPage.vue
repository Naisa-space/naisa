<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import { fetchProjectMatch, matchEndTexts, MatchHistory, matchStateBadges, matchStateLabels, useMatch } from '@/entities/moving-match'
import { fetchPartnerOptions, formatDateTime, type PartnerOptions } from '@/entities/partner'
import { formatRemaining, OfferTermsList } from '@/entities/quote-offer'
import { MatchActions } from '@/features/process-match'
import { PartnerRequestSummaryCard } from '@/widgets/partner-request-summary'

/** 사용자가 고른 업체와의 매칭. 수락을 기다리는 동안 상태가 바뀌면 스스로 새로 읽는다. */
const props = defineProps<{ id: string; matchId: string }>()
const { match, error, notice, load, changed, stale, reset } = useMatch(() => fetchProjectMatch(Number(props.id), Number(props.matchId)))
const options = ref<PartnerOptions | null>(null)
// 이름을 못 읽어도 코드로 보여 준다.
fetchPartnerOptions().then((loaded) => { options.value = loaded }, () => undefined)
watch(() => [props.id, props.matchId], reset, { immediate: true })
const offersPath = computed(() => `/work-spaces/${props.id}/quotes/${match.value?.requestId}/offers`)
const ended = computed(() => match.value?.closeReason && matchEndTexts[match.value.closeReason])
/** 확정 전에 끝났으면 같은 요청의 견적에서 다시 고를 수 있다. */
const reselectable = computed(() => ['REJECTED', 'SELECTION_CANCELLED', 'OFFER_WITHDRAWN', 'OFFER_EXPIRED'].includes(match.value?.closeReason ?? ''))
</script>

<template>
  <section aria-labelledby="match-title">
    <RouterLink v-if="match" :to="offersPath" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 받은 견적
    </RouterLink>
    <UiAlert v-if="error" variant="danger" class="mt-6">
      {{ error }}
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!match" class="mt-6 h-96" />
    <template v-else>
      <header class="mt-4 flex flex-wrap items-center gap-3">
        <h1 id="match-title" class="text-black-h1">{{ match.company.name }}</h1>
        <UiBadge :variant="matchStateBadges[match.state]" data-testid="match-state" aria-live="polite">{{ matchStateLabels[match.state] }}</UiBadge>
      </header>
      <p class="mt-2 text-gray700-sub">선택 {{ formatDateTime(match.selectedAt) }} · 견적 요청 #{{ match.requestId }}</p>
      <UiAlert v-if="notice" variant="warning" class="mt-4" data-testid="stale-notice">{{ notice }}</UiAlert>

      <section v-if="match.state === 'PENDING'" class="card-white-base mt-4 p-5" aria-labelledby="match-waiting-title">
        <h2 id="match-waiting-title" class="text-black-h3">업체의 수락을 기다리고 있어요</h2>
        <p class="mt-2 text-gray700-psm">
          업체가 {{ formatDateTime(match.offer.validUntil) }}까지 수락하면 매칭이 확정돼요.
          <strong class="text-evergreen">{{ formatRemaining(match.offer.validUntil) }}</strong>
        </p>
        <p class="mt-1 text-gray500-small">이 화면은 자동으로 새로 고쳐져요. 확정되기 전에는 업체에 연락처와 상세 주소가 보이지 않아요.</p>
      </section>
      <UiAlert v-else-if="ended" variant="warning" class="mt-4" data-testid="match-ended">
        {{ ended }}<template v-if="match.rejectReason"> 사유: {{ match.rejectReason }}</template>
        <template v-if="reselectable" #action>
          <RouterLink :to="offersPath" class="text-evergreen-a">다른 견적 보기</RouterLink>
        </template>
      </UiAlert>
      <MatchActions class="mt-4" :match="match" @changed="changed" @stale="stale" />

      <section class="card-white-base mt-4 p-5" aria-labelledby="match-offer-title">
        <h2 id="match-offer-title" class="text-black-h3">선택한 견적</h2>
        <p class="mt-1 text-gray500-small">선택할 때의 금액과 조건이에요. 업체가 견적을 고쳐도 바뀌지 않아요.</p>
        <OfferTermsList class="mt-4" :terms="match.offer" :service-options="options?.serviceOptions" />
      </section>
      <section class="card-white-base mt-4 p-5" aria-labelledby="match-move-title">
        <h2 id="match-move-title" class="text-black-h3">이사 조건</h2>
        <PartnerRequestSummaryCard class="mt-4" :request="match.move" :options="options" />
      </section>
      <MatchHistory class="mt-4" :history="match.history" />
    </template>
  </section>
</template>
