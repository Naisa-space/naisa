<script setup lang="ts">
import { UiButton, UiSkeleton } from '@naisa/ui'
import { ref, watch } from 'vue'

import {
  AdminFailureAlert,
  AdminPager,
  fetchCompanyOperationStats,
  metricLink,
  metrics,
  useAdminLoad,
  useAdminQuery,
} from '@/entities/admin'

/** 업체별 통계. 위 카드와 같은 기간을 센다. 활동이 없는 승인 업체도 0으로 보인다. */
const props = defineProps<{ from: string; to: string }>()
const { page, common, filter, goPage } = useAdminQuery()
const keyword = ref('')
watch(() => common.value.q, (value) => { keyword.value = value ?? '' }, { immediate: true })

const { data: result, failure, loading, load } = useAdminLoad(
  () => ({ from: props.from, to: props.to, q: common.value.q, page: page.value, size: common.value.size }),
  // 새 기간을 읽는 동안 이전 수가 남으므로, 링크에는 그 수를 센 기간을 쓴다.
  async (query) => ({ ...await fetchCompanyOperationStats(query), period: { from: query.from, to: query.to } }),
)
const columns = ['offersSubmitted', 'matchesConfirmed', 'matchesCompleted', 'matchesCancelled', 'reportsReceived', 'reportsHandled'] as const
</script>

<template>
  <section class="mt-6" aria-labelledby="company-stats-title">
    <div class="flex flex-wrap items-end justify-between gap-3">
      <h2 id="company-stats-title" class="text-black-h3">업체별 통계</h2>
      <form class="flex gap-2" role="search" @submit.prevent="filter({ q: keyword.trim() || undefined })">
        <input v-model="keyword" class="input-white-base w-48" type="search" placeholder="업체명" aria-label="업체명" maxlength="100" />
        <UiButton type="submit" variant="outline">검색</UiButton>
      </form>
    </div>
    <AdminFailureAlert v-if="failure" class="mt-3" :failure="failure" subject="업체별 통계" @retry="load" />
    <UiSkeleton v-else-if="!result" class="mt-3 h-64" role="status" aria-label="업체별 통계를 불러오는 중" />
    <template v-else>
      <div class="card-white-base mt-3 overflow-x-auto" :aria-busy="loading">
        <table class="w-full min-w-[44rem] text-left text-sm">
          <thead class="border-b border-gray200 text-gray500-small">
            <tr>
              <th class="px-4 py-3">업체</th>
              <th v-for="column in columns" :key="column" class="px-4 py-3 text-right">{{ metrics[column].label }}</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-gray200">
            <tr v-if="result.content.length === 0">
              <td :colspan="columns.length + 1" class="px-4 py-10 text-center text-gray700-psm">조건에 맞는 업체가 없어요.</td>
            </tr>
            <tr v-for="row in result.content" :key="row.companyId" :data-testid="`company-${row.companyId}`">
              <th scope="row" class="px-4 py-3 font-medium text-black">{{ row.companyName }}</th>
              <td v-for="column in columns" :key="column" class="px-4 py-3 text-right text-gray700">
                <RouterLink
                  v-if="row[column] > 0" :to="metricLink(column, result.period, row.companyId)" class="text-evergreen-a"
                  :aria-label="`${row.companyName} ${metrics[column].label} ${row[column]}건 보기`"
                >{{ row[column].toLocaleString('ko-KR') }}</RouterLink>
                <template v-else>0</template>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <AdminPager :page="page" :total-pages="result.totalPages" label="업체별 통계" @go="goPage" />
    </template>
  </section>
</template>
