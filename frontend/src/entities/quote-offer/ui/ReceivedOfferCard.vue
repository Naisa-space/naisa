<script setup lang="ts">
import { UiBadge } from '@naisa/ui'

import { RatingSummary } from '@/entities/company-review'
import { formatDateTime } from '@/entities/partner'

import { codeLabel, formatWon, offerStateBadges, offerStateLabels, vehicleSizeLabels } from '../lib/labels'
import type { ReceivedOfferSummary } from '../model/received'

/** 받은 견적 한 장. 관심·비교 선택 같은 동작은 actions 슬롯으로 받는다. */
defineProps<{ offer: ReceivedOfferSummary; to: string; serviceOptions?: { code: string; label: string }[] }>()
</script>

<template>
  <article class="card-white-base grid gap-3 p-5" :aria-label="`${offer.company.name} 견적`">
    <header class="flex flex-wrap items-start justify-between gap-3">
      <div>
        <h3 class="flex flex-wrap items-center gap-2 text-black-h3">
          {{ offer.company.name }}
          <UiBadge :variant="offerStateBadges[offer.state]" data-testid="offer-state">{{ offerStateLabels[offer.state] }}</UiBadge>
        </h3>
        <p class="mt-1 text-gray500-small"><RatingSummary :company="offer.company" /></p>
      </div>
      <p class="text-right">
        <span class="block text-gray500-small">확정 총액</span>
        <strong :class="offer.state === 'VALID' || offer.state === 'MATCHED' ? 'text-black-h2' : 'text-black-h2 line-through decoration-1'" data-testid="offer-total">{{ formatWon(offer.totalWon) }}</strong>
      </p>
    </header>
    <dl class="grid gap-x-6 gap-y-1 text-gray700-psm sm:grid-cols-2">
      <div class="flex gap-2">
        <dt class="shrink-0 text-gray500">차량·인원</dt>
        <dd>{{ vehicleSizeLabels[offer.transport.vehicleSize] }} {{ offer.transport.vehicleCount }}대 · {{ offer.transport.crewCount }}명</dd>
      </div>
      <div class="flex gap-2">
        <dt class="shrink-0 text-gray500">포함 서비스</dt>
        <dd>{{ offer.includedServices.map((code) => codeLabel(serviceOptions, code)).join(', ') || '없음' }}</dd>
      </div>
      <div class="flex gap-2">
        <dt class="shrink-0 text-gray500">제출</dt>
        <dd>{{ formatDateTime(offer.submittedAt) }}</dd>
      </div>
      <div class="flex gap-2">
        <dt class="shrink-0 text-gray500">{{ offer.withdrawnAt ? '철회' : '유효기간' }}</dt>
        <dd>{{ offer.withdrawnAt ? formatDateTime(offer.withdrawnAt) : `${offer.validUntilDate}까지` }}</dd>
      </div>
    </dl>
    <p v-if="offer.conditionalExtraCount > 0" class="text-gray700-psm">
      총액에 없는 조건부 추가 비용이 {{ offer.conditionalExtraCount }}개 있어요. 상세에서 조건을 확인해 주세요.
    </p>
    <footer class="flex flex-wrap items-center justify-between gap-3">
      <div class="flex flex-wrap items-center gap-3"><slot name="actions" /></div>
      <RouterLink :to="to" class="btn btn-sm btn-white-outline" :aria-label="`${offer.company.name} 견적 상세 보기`">상세 보기</RouterLink>
    </footer>
  </article>
</template>
