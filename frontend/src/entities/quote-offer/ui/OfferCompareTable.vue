<script setup lang="ts">
import { UiBadge } from '@naisa/ui'
import { computed } from 'vue'

import { ratingText } from '@/entities/company-review'
import { formatDateTime } from '@/entities/partner'

import { codeLabel, formatWon, offerStateBadges, offerStateLabels, vehicleSizeLabels } from '../lib/labels'
import type { ReceivedOffer } from '../model/received'
import type { ConditionalCost, CostLine } from '../model/types'

/** 고른 견적을 업체별 열로 나란히 보여 준다. 최저가는 유효한 견적 사이에서만 표시한다. */
const props = defineProps<{ offers: ReceivedOffer[]; serviceOptions?: { code: string; label: string }[] }>()
/** 열마다 놓을 동작(업체 선택 등) */
defineSlots<{ actions?(props: { offer: ReceivedOffer }): unknown }>()

const lowest = computed(() => Math.min(...props.offers.filter((offer) => offer.state === 'VALID').map((offer) => offer.totalWon)))
const isLowest = (offer: ReceivedOffer) => offer.state === 'VALID' && offer.totalWon === lowest.value
const costs = (lines: CostLine[]) => lines.map((line) => `${line.name} ${formatWon(line.amountWon)}`)
const conditional = (lines: ConditionalCost[]) => lines.map((line) => `${line.name} ${formatWon(line.amountWon)} · ${line.condition}`)
const rows: { label: string; values: (offer: ReceivedOffer) => string[] }[] = [
  { label: '기본 비용', values: (offer) => [formatWon(offer.baseWon)] },
  { label: '상세 항목', values: (offer) => costs(offer.details) },
  { label: '확정 추가 비용', values: (offer) => costs(offer.fixedExtras) },
  { label: '조건부 추가 비용 (총액 제외)', values: (offer) => conditional(offer.conditionalExtras) },
  { label: '포함 서비스', values: (offer) => offer.includedServices.map((code) => codeLabel(props.serviceOptions, code)) },
  { label: '차량', values: ({ transport }) => [`${vehicleSizeLabels[transport.vehicleSize]} ${transport.vehicleCount}대`] },
  { label: '작업 인원', values: ({ transport }) => [`${transport.crewCount}명`] },
  { label: '제출일', values: (offer) => [formatDateTime(offer.submittedAt)] },
  { label: '유효기간', values: (offer) => [`${offer.validUntilDate}까지`] },
  { label: '평점', values: ({ company }) => [ratingText(company)] },
]
</script>

<template>
  <div class="card-white-base overflow-x-auto p-5" tabindex="0" role="region" aria-label="견적 비교표">
    <table class="w-full min-w-[36rem] table-fixed text-left text-gray700-psm">
      <caption class="sr-only">업체별 견적 비교</caption>
      <thead>
        <tr class="border-b border-gray200 align-top">
          <td class="w-32 py-3 pr-3"></td>
          <th v-for="offer in offers" :key="offer.id" scope="col" class="py-3 pr-3">
            <span class="block text-black-h4 break-words">{{ offer.company.name }}</span>
            <UiBadge :variant="offerStateBadges[offer.state]" class="mt-1">{{ offerStateLabels[offer.state] }}</UiBadge>
          </th>
        </tr>
      </thead>
      <tbody class="divide-y divide-gray200">
        <tr class="align-top">
          <th scope="row" class="py-3 pr-3 text-black-h4">확정 총액</th>
          <td v-for="offer in offers" :key="offer.id" class="py-3 pr-3" data-testid="compare-total">
            <strong class="text-black-h3">{{ formatWon(offer.totalWon) }}</strong>
            <span v-if="isLowest(offer)" class="block text-sm font-medium text-evergreen">고른 견적 중 최저가</span>
          </td>
        </tr>
        <tr v-for="row in rows" :key="row.label" class="align-top">
          <th scope="row" class="py-3 pr-3 font-medium">{{ row.label }}</th>
          <td v-for="offer in offers" :key="offer.id" class="py-3 pr-3 break-words">
            <span v-if="row.values(offer).length === 0" class="text-gray500-small">없음</span>
            <span v-for="(value, index) in row.values(offer)" :key="index" class="block">{{ value }}</span>
          </td>
        </tr>
        <tr v-if="$slots.actions" class="align-top">
          <td></td>
          <td v-for="offer in offers" :key="offer.id" class="py-3 pr-3"><slot name="actions" :offer="offer" /></td>
        </tr>
      </tbody>
    </table>
  </div>
</template>
