<script setup lang="ts">
import { UiSkeleton } from '@naisa/ui'

import {
  AdminFailureAlert,
  AdminSearchForm,
  fetchOperationStats,
  type Metric,
  metricLink,
  metrics,
  useAdminLoad,
  useAdminQuery,
} from '@/entities/admin'

import CompanyStats from './CompanyStats.vue'

/** 서비스 운영 통계. 카드를 누르면 같은 조건의 목록이 열려 수를 확인할 수 있다. */
const MAX_DAYS = 366
const { common, filter } = useAdminQuery()
const { data: stats, failure, loading, load } = useAdminLoad(
  () => ({ from: common.value.from, to: common.value.to }),
  fetchOperationStats,
)
const entries = Object.entries(metrics) as [Metric, (typeof metrics)[Metric]][]
</script>

<template>
  <section aria-labelledby="admin-stats-title">
    <h1 id="admin-stats-title" class="text-black-h1">운영 통계</h1>
    <AdminSearchForm
      class="mt-6" period-label="집계 기간 (한국 시간)" :max-days="MAX_DAYS"
      :from="common.from ?? stats?.from" :to="common.to ?? stats?.to" @search="filter"
    />

    <AdminFailureAlert v-if="failure" class="mt-6" :failure="failure" subject="운영 통계" @retry="load" />
    <div v-else-if="!stats" class="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4" role="status" aria-label="운영 통계를 불러오는 중">
      <UiSkeleton v-for="index in 8" :key="index" class="h-28" />
    </div>
    <template v-else>
      <p class="mt-6 text-gray700-psm" aria-live="polite" data-testid="stats-period">
        {{ stats.from }} 0시부터 {{ stats.to }} 24시까지
      </p>
      <ul class="mt-3 grid gap-4 sm:grid-cols-2 lg:grid-cols-4" :aria-busy="loading">
        <li v-for="[key, metric] in entries" :key="key">
          <RouterLink :to="metricLink(key, stats)" class="card-white-base block h-full p-5 hover:border-evergreen" :data-testid="key">
            <p class="text-gray700-label">{{ metric.label }}</p>
            <p class="mt-2 text-black-h1">{{ stats.counts[key].toLocaleString('ko-KR') }}</p>
          </RouterLink>
        </li>
        <li>
          <RouterLink :to="{ name: 'admin-reports', query: { status: 'RECEIVED' } }" class="card-white-base block h-full p-5 hover:border-evergreen" data-testid="openReports">
            <p class="text-gray700-label">처리 대기 신고</p>
            <p class="mt-2 text-black-h1" :class="stats.openReports > 0 ? 'text-orange700-warning' : ''">{{ stats.openReports.toLocaleString('ko-KR') }}</p>
            <p class="text-gray500-small">기간과 관계없이 지금</p>
          </RouterLink>
        </li>
      </ul>

      <CompanyStats :from="stats.from" :to="stats.to" />

      <section class="card-white-base mt-6 p-6" aria-labelledby="stats-basis-title">
        <h2 id="stats-basis-title" class="text-black-h3">집계 기준</h2>
        <dl class="mt-3 grid gap-2 text-gray700-psm sm:grid-cols-2">
          <div v-for="[key, metric] in entries" :key="key">
            <dt class="text-gray500-small">{{ metric.label }}</dt><dd>{{ metric.basis }}</dd>
          </div>
        </dl>
        <p class="mt-3 text-gray500-small">
          화면을 열 때마다 원본을 다시 세요. 한 매칭이 기간 안에 확정되고 취소됐으면 양쪽에 모두 들어가요.
          업체별 신고 수는 업체를 대상으로 한 신고만 세서, 합이 전체 신고 수와 다를 수 있어요.
        </p>
      </section>
    </template>
  </section>
</template>
