<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, watch } from 'vue'

import {
  CancelRequestNotice,
  fetchCustomerContact,
  fetchMatchLayout,
  fetchPartnerMatch,
  type MatchAddress,
  matchEndTexts,
  MatchHistory,
  MatchProgress,
  matchStateBadges,
  matchStateLabels,
  useMatch,
  useMatchContact,
} from '@/entities/moving-match'
import { formatDateTime, usePartnerProfileStore } from '@/entities/partner'
import { formatRemaining, OfferTermsList } from '@/entities/quote-offer'
import { preferredTimeLabels } from '@/entities/quote-request'
import { MatchActions } from '@/features/process-match'
import { ReadOnlyLayoutViewer } from '@/widgets/layout-canvas'
import { PartnerRequestSummaryCard } from '@/widgets/partner-request-summary'
import { QuoteAttachments } from '@/widgets/quote-attachments'

/** 업체가 보는 매칭 상세. 고객 연락처와 상세 주소는 확정된 뒤에만 따로 불러온다. */
const props = defineProps<{ matchId: string }>()
const store = usePartnerProfileStore()
const { match, error, notice, load, changed, stale, reset } = useMatch(() => fetchPartnerMatch(Number(props.matchId)))
const { contact, contactError, contactOpen, loadContact } = useMatchContact(match, (found) => fetchCustomerContact(found.id))
const places = computed(() => (contact.value ? [{ label: '출발지', place: contact.value.origin }, { label: '도착지', place: contact.value.destination }] : []))
const addressOf = ({ postalCode, address, addressDetail }: MatchAddress) =>
  [postalCode && `(${postalCode})`, address, addressDetail].filter(Boolean).join(' ') || '입력한 주소가 없어요'
/** 끝난 매칭은 이력으로, 확정된 매칭은 이사 일정으로, 그 밖에는 받은 요청으로 돌아간다. */
const back = computed(() => {
  if (match.value?.closeReason || match.value?.state === 'COMPLETED') return { to: '/partner/console/history', label: '매칭 이력' }
  return contactOpen.value ? { to: '/partner/console/moves', label: '이사 일정' } : { to: '/partner/console/matches', label: '받은 매칭 요청' }
})
watch(() => props.matchId, reset, { immediate: true })
const ended = computed(() => match.value?.closeReason && matchEndTexts[match.value.closeReason])
</script>

<template>
  <section aria-labelledby="partner-match-title">
    <RouterLink :to="back.to" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> {{ back.label }}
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

      <MatchProgress v-if="!match.closeReason" class="mt-4" :match="match" />

      <section v-if="match.state === 'PENDING'" class="card-white-base mt-4 p-5" aria-labelledby="match-answer-title">
        <h2 id="match-answer-title" class="text-black-h3">고객이 수락을 기다리고 있어요</h2>
        <p class="mt-2 text-gray700-psm">
          답변 기한 {{ formatDateTime(match.offer.validUntil) }} <strong class="text-evergreen">{{ formatRemaining(match.offer.validUntil) }}</strong>
        </p>
        <p class="mt-1 text-gray500-small">고객 연락처와 상세 주소는 수락해 매칭이 확정된 뒤에 공개돼요.</p>
      </section>
      <section v-else-if="contactOpen" class="card-white-base mt-4 p-5" aria-labelledby="match-customer-title">
        <h2 id="match-customer-title" class="text-black-h3">고객과 이사 장소</h2>
        <p class="mt-2 text-gray700-psm" data-testid="match-schedule">
          이사일 {{ match.move.schedule.moveDate }} · {{ preferredTimeLabels[match.move.schedule.preferredTime] }} · 확정 {{ formatDateTime(match.confirmedAt) }}
        </p>
        <UiAlert v-if="contactError" variant="danger" class="mt-3">
          {{ contactError }}
          <template #action><UiButton size="sm" variant="dangerline" @click="loadContact">다시 시도</UiButton></template>
        </UiAlert>
        <UiSkeleton v-else-if="!contact" class="mt-3 h-24" />
        <dl v-else class="mt-3 grid gap-4 text-gray700-psm sm:grid-cols-2" data-testid="customer-contact">
          <div class="sm:col-span-2">
            <dt class="text-black-h4">고객 연락처</dt>
            <dd class="mt-1">{{ contact.name }} · <a v-if="contact.phone" :href="`tel:${contact.phone}`" class="text-evergreen-a">{{ contact.phone }}</a></dd>
          </div>
          <div v-for="item in places" :key="item.label">
            <dt class="text-black-h4">{{ item.label }} 상세 주소</dt>
            <dd class="mt-1 break-words">{{ addressOf(item.place) }}</dd>
          </div>
        </dl>
        <p class="mt-3 text-gray500-small">이 이사를 위해서만 사용해 주세요. 매칭 취소가 확정되면 더 볼 수 없어요.</p>
      </section>
      <UiAlert v-else-if="ended" variant="warning" class="mt-4" data-testid="match-ended">
        {{ ended }}<template v-if="match.rejectReason"> 사유: {{ match.rejectReason }}</template>
      </UiAlert>
      <CancelRequestNotice v-if="match.cancelRequest" class="mt-4" :request="match.cancelRequest" viewer="COMPANY" />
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
      <QuoteAttachments
        v-if="match.state === 'PENDING' || contactOpen" :key="String(contactOpen)" class="mt-4" :request-id="match.requestId"
        :layout-fetcher="contactOpen ? () => fetchMatchLayout(Number(matchId)) : undefined"
      >
        <template #layout="{ page }"><ReadOnlyLayoutViewer :key="page.id" :page="page" /></template>
      </QuoteAttachments>
      <MatchHistory class="mt-4" :history="match.history" />
    </template>
  </section>
</template>
