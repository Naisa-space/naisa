<script setup lang="ts">
import { UiBadge } from '@naisa/ui'

import { type AdminQuoteRequest, quoteStatusBadges, useCodeLabels } from '@/entities/admin'
import { formatDateTime } from '@/entities/partner'
import { quoteStatusLabels } from '@/entities/quote-request'

defineProps<{ rows: AdminQuoteRequest[] }>()
const codes = useCodeLabels()
</script>

<template>
  <table class="w-full min-w-[48rem] text-left text-sm">
    <thead class="border-b border-gray200 text-gray500-small">
      <tr>
        <th class="px-4 py-3">요청</th>
        <th class="px-4 py-3">상태</th>
        <th class="px-4 py-3">이사</th>
        <th class="px-4 py-3">이사일</th>
        <th class="px-4 py-3 text-right">받은 견적</th>
        <th class="px-4 py-3">게시</th>
        <th class="px-4 py-3">모집 마감</th>
      </tr>
    </thead>
    <tbody class="divide-y divide-gray200">
      <tr v-if="rows.length === 0">
        <td colspan="7" class="px-4 py-10 text-center text-gray700-psm">조건에 맞는 견적 요청이 없어요.</td>
      </tr>
      <tr v-for="row in rows" :key="row.id" class="hover:bg-gray100" :data-testid="`request-${row.id}`">
        <td class="px-4 py-3">
          <RouterLink :to="`/admin/quotes/${row.id}`" class="text-evergreen-a font-medium">요청 #{{ row.id }}</RouterLink>
        </td>
        <td class="px-4 py-3"><UiBadge :variant="quoteStatusBadges[row.status]">{{ quoteStatusLabels[row.status] }}</UiBadge></td>
        <td class="px-4 py-3 text-gray700">
          {{ codes.region(row.fromRegion) }} → {{ codes.region(row.toRegion) }}
          <p class="text-gray500-small">{{ codes.moveType(row.moveType) }}</p>
        </td>
        <td class="px-4 py-3 text-gray700">{{ row.moveDate }}</td>
        <td class="px-4 py-3 text-right text-gray700">{{ row.offerCount }}건</td>
        <td class="px-4 py-3 text-gray500-small">{{ formatDateTime(row.publishedAt) }}</td>
        <td class="px-4 py-3 text-gray500-small">{{ formatDateTime(row.closesAt) }}</td>
      </tr>
    </tbody>
  </table>
</template>
