<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import { RatingSummary } from '@/entities/company-review'
import {
  CancelRequestNotice,
  fetchCompanyContact,
  fetchProjectMatch,
  matchEndTexts,
  MatchHistory,
  MatchProgress,
  type MatchState,
  matchStateBadges,
  matchStateLabels,
  useMatch,
  useMatchContact,
} from '@/entities/moving-match'
import { fetchPartnerOptions, formatDateTime, type PartnerOptions } from '@/entities/partner'
import { codeLabel, formatRemaining, OfferTermsList } from '@/entities/quote-offer'
import { preferredTimeLabels } from '@/entities/quote-request'
import { MatchActions } from '@/features/process-match'
import { PartnerRequestSummaryCard } from '@/widgets/partner-request-summary'

/** 사용자가 고른 업체와의 매칭. 수락을 기다리는 동안 상태가 바뀌면 스스로 새로 읽는다. */
const props = defineProps<{ id: string; matchId: string }>()
const { match, error, notice, load, changed, stale, reset } = useMatch(() => fetchProjectMatch(Number(props.id), Number(props.matchId)))
const { contact, contactError, contactOpen, loadContact } = useMatchContact(match, (found) => fetchCompanyContact(Number(props.id), found.id))
const options = ref<PartnerOptions | null>(null)
// 이름을 못 읽어도 코드로 보여 준다.
fetchPartnerOptions().then((loaded) => { options.value = loaded }, () => undefined)
watch(() => [props.id, props.matchId], reset, { immediate: true })
const offersPath = computed(() => `/work-spaces/${props.id}/quotes/${match.value?.requestId}/offers`)
const ended = computed(() => match.value?.closeReason && matchEndTexts[match.value.closeReason])
/** 확정 전에 끝났으면 같은 요청의 견적에서 다시 고를 수 있다. */
const reselectable = computed(() => ['REJECTED', 'SELECTION_CANCELLED', 'OFFER_WITHDRAWN', 'OFFER_EXPIRED'].includes(match.value?.closeReason ?? ''))
/** 확정 뒤 상태별 안내 */
const confirmedTexts: Partial<Record<MatchState, string>> = {
  CONFIRMED: '이사 매칭이 확정됐어요',
  CANCEL_PENDING: '취소를 협의하고 있어요',
  IN_PROGRESS: '이사를 진행하고 있어요',
  COMPLETED: '이사를 마쳤어요',
}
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
      <p class="mt-2 text-gray700-sub">선택 {{ formatDateTime(match.selectedAt) }} · 견적 요청 #{{ match.requestId }} · <RouterLink :to="`/work-spaces/${id}/matches`" class="text-evergreen-a">매칭 이력</RouterLink> · <RouterLink :to="`/partners/${match.company.id}`" class="text-evergreen-a">업체 프로필·리뷰</RouterLink> · <RatingSummary :company="match.company" class="align-middle" /></p>
      <UiAlert v-if="notice" variant="warning" class="mt-4" data-testid="stale-notice">{{ notice }}</UiAlert>

      <MatchProgress v-if="!match.closeReason" class="mt-4" :match="match" />

      <section v-if="match.state === 'PENDING'" class="card-white-base mt-4 p-5" aria-labelledby="match-waiting-title">
        <h2 id="match-waiting-title" class="text-black-h3">업체의 수락을 기다리고 있어요</h2>
        <p class="mt-2 text-gray700-psm">
          업체가 {{ formatDateTime(match.offer.validUntil) }}까지 수락하면 매칭이 확정돼요.
          <strong class="text-evergreen">{{ formatRemaining(match.offer.validUntil) }}</strong>
        </p>
        <p class="mt-1 text-gray500-small">이 화면은 자동으로 새로 고쳐져요. 확정되기 전에는 업체에 연락처와 상세 주소가 보이지 않아요.</p>
      </section>
      <section v-else-if="contactOpen" class="card-white-base mt-4 p-5" aria-labelledby="match-confirmed-title">
        <h2 id="match-confirmed-title" class="text-black-h3">{{ confirmedTexts[match.state] }}</h2>
        <dl class="mt-3 grid gap-4 text-gray700-psm sm:grid-cols-2">
          <div>
            <dt class="text-black-h4">이사 일정</dt>
            <dd class="mt-1" data-testid="match-schedule">{{ match.move.schedule.moveDate }} · {{ preferredTimeLabels[match.move.schedule.preferredTime] }}</dd>
            <dd>{{ codeLabel(options?.regions, match.move.fromRegion) }} → {{ codeLabel(options?.regions, match.move.toRegion) }}</dd>
            <dd class="text-gray500-small">확정 {{ formatDateTime(match.confirmedAt) }}</dd>
          </div>
          <div>
            <dt class="text-black-h4">업체 연락처</dt>
            <dd v-if="contactError" class="mt-1">
              {{ contactError }} <UiButton size="sm" variant="outline" @click="loadContact">다시 시도</UiButton>
            </dd>
            <dd v-else-if="!contact" class="mt-1"><UiSkeleton class="h-10" /></dd>
            <template v-else>
              <dd class="mt-1" data-testid="company-contact">{{ contact.companyName }}<template v-if="contact.representativeName"> · 대표 {{ contact.representativeName }}</template></dd>
              <dd><a v-if="contact.phone" :href="`tel:${contact.phone}`" class="text-evergreen-a">{{ contact.phone }}</a><template v-else>등록된 연락처가 없어요</template></dd>
            </template>
          </div>
        </dl>
        <p class="mt-3 text-gray500-small">업체에는 내 이름·연락처, 출발지·도착지 상세 주소와 첨부한 배치도가 공개돼요.</p>
        <RouterLink v-if="match.state === 'COMPLETED'" :to="`/work-spaces/${id}/matches/${match.id}/review`" class="btn btn-sm btn-white-outline mt-4">업체 리뷰 쓰기·보기</RouterLink>
      </section>
      <UiAlert v-else-if="ended" variant="warning" class="mt-4" data-testid="match-ended">
        {{ ended }}<template v-if="match.rejectReason"> 사유: {{ match.rejectReason }}</template>
        <template v-if="match.closeReason === 'CANCEL_AGREED'"> 견적 요청 상세에서 같은 조건으로 다시 요청할 수 있어요.</template>
        <template v-if="reselectable || match.closeReason === 'CANCEL_AGREED'" #action>
          <RouterLink v-if="reselectable" :to="offersPath" class="text-evergreen-a">다른 견적 보기</RouterLink>
          <RouterLink v-else :to="`/work-spaces/${id}/quotes/${match.requestId}`" class="text-evergreen-a">견적 요청 보기</RouterLink>
        </template>
      </UiAlert>
      <CancelRequestNotice v-if="match.cancelRequest" class="mt-4" :request="match.cancelRequest" viewer="REQUESTER" />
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
