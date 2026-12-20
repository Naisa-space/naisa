<script setup lang="ts">
import { UiBadge } from '@naisa/ui'

import { formatDateTime } from '@/entities/partner'
import { formatWon, offerStateBadges, offerStateLabels } from '@/entities/quote-offer'

import type { AdminQuoteOffer } from '../model/quote'

/** 업체가 제출한 견적 목록. 요청 상세에서는 요청 열을 뺀다. */
defineProps<{ rows: AdminQuoteOffer[]; showRequest?: boolean; emptyText: string }>()
</script>

<template>
  <table class="w-full min-w-[44rem] text-left text-sm">
    <thead class="border-b border-gray200 text-gray500-small">
      <tr>
        <th class="px-4 py-3">견적</th>
        <th v-if="showRequest" class="px-4 py-3">요청</th>
        <th class="px-4 py-3">업체</th>
        <th class="px-4 py-3">상태</th>
        <th class="px-4 py-3 text-right">총액</th>
        <th class="px-4 py-3">첫 제출</th>
        <th class="px-4 py-3">유효기간</th>
      </tr>
    </thead>
    <tbody class="divide-y divide-gray200">
      <tr v-if="rows.length === 0">
        <td :colspan="showRequest ? 7 : 6" class="px-4 py-10 text-center text-gray700-psm">{{ emptyText }}</td>
      </tr>
      <tr v-for="row in rows" :key="row.id" :data-testid="`offer-${row.id}`">
        <td class="px-4 py-3 text-black">
          #{{ row.id }}
          <p v-if="row.revision > 1" class="text-gray500-small">{{ row.revision - 1 }}번 수정</p>
        </td>
        <td v-if="showRequest" class="px-4 py-3">
          <RouterLink :to="`/admin/quotes/${row.requestId}`" class="text-evergreen-a font-medium">요청 #{{ row.requestId }}</RouterLink>
        </td>
        <td class="px-4 py-3">
          <RouterLink :to="`/admin/applications/${row.companyId}`" class="text-evergreen-a">{{ row.companyName }}</RouterLink>
        </td>
        <td class="px-4 py-3"><UiBadge :variant="offerStateBadges[row.state]">{{ offerStateLabels[row.state] }}</UiBadge></td>
        <td class="px-4 py-3 text-right text-gray700">{{ formatWon(row.totalWon) }}</td>
        <td class="px-4 py-3 text-gray500-small">{{ formatDateTime(row.submittedAt) }}</td>
        <td class="px-4 py-3 text-gray500-small">
          {{ row.withdrawnAt ? `${formatDateTime(row.withdrawnAt)} 철회` : `${formatDateTime(row.validUntil)}까지` }}
        </td>
      </tr>
    </tbody>
  </table>
</template>
