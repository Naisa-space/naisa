<script setup lang="ts">
import { UiBadge, UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import { computed } from 'vue'

import {
  AdminFailureAlert,
  AdminPager,
  AdminSearchForm,
  CompanyFilterNotice,
  fetchAdminReports,
  pickOption,
  type ReportBasis,
  reportReasonLabels,
  type ReportStatus,
  reportStatusBadges,
  reportStatusLabels,
  reportTargetLabels,
  type ReportTargetType,
  useAdminLoad,
  useAdminQuery,
} from '@/entities/admin'
import { formatDateTime } from '@/entities/partner'

/** 회원·업체·리뷰 신고 목록 */
const { text, page, common, filter, goPage } = useAdminQuery()

const statuses = Object.keys(reportStatusLabels) as ReportStatus[]
const targets = Object.keys(reportTargetLabels) as ReportTargetType[]
const statusOptions: { value: 'ALL' | ReportStatus; label: string }[] =
  [{ value: 'ALL', label: '전체' }, ...statuses.map((value) => ({ value, label: reportStatusLabels[value] }))]
const targetOptions: { value: 'ALL' | ReportTargetType; label: string }[] =
  [{ value: 'ALL', label: '모든 대상' }, ...targets.map((value) => ({ value, label: reportTargetLabels[value] }))]
const basisOptions: { value: ReportBasis; label: string }[] = [
  { value: 'RECEIVED', label: '접수한 날' },
  { value: 'HANDLED', label: '처리한 날' },
]

const status = computed({
  get: () => pickOption(text('status'), statuses) ?? 'ALL',
  set: (value) => void filter({ status: value === 'ALL' ? undefined : value }),
})
const targetType = computed({
  get: () => pickOption(text('targetType'), targets) ?? 'ALL',
  // 업체 하나만 보던 조건은 업체 신고에만 맞는다.
  set: (value) => void filter({ targetType: value === 'ALL' ? undefined : value, companyId: undefined }),
})
const basis = computed<ReportBasis>({
  get: () => (text('basis') === 'HANDLED' ? 'HANDLED' : 'RECEIVED'),
  set: (value) => void filter({ basis: value === 'RECEIVED' ? undefined : value }),
})

const { data: result, failure, loading, load } = useAdminLoad(
  () => {
    const { companyId, from, to, size } = common.value
    return {
      status: status.value === 'ALL' ? undefined : status.value,
      targetType: companyId ? 'COMPANY' as const : targetType.value === 'ALL' ? undefined : targetType.value,
      targetId: companyId, basis: basis.value, from, to, page: page.value, size,
    }
  },
  fetchAdminReports,
)
</script>

<template>
  <section aria-labelledby="admin-reports-title">
    <h1 id="admin-reports-title" class="text-black-h1">신고 관리</h1>
    <div class="mt-6 grid gap-3">
      <div class="flex flex-wrap gap-3">
        <UiSegmentedControl v-model="status" label="처리 상태" :options="statusOptions" />
        <UiSegmentedControl v-model="targetType" label="신고 대상" :options="targetOptions" />
      </div>
      <div class="flex flex-wrap items-end gap-2">
        <UiSegmentedControl v-model="basis" label="기간 기준" :options="basisOptions" />
        <AdminSearchForm
          :period-label="basis === 'HANDLED' ? '처리한 날' : '접수한 날'"
          :from="common.from" :to="common.to" @search="filter"
        />
      </div>
      <p v-if="basis === 'HANDLED'" class="text-gray500-small">처리를 마친 신고만 보여요.</p>
    </div>
    <CompanyFilterNotice v-if="common.companyId" :company-id="common.companyId" @clear="filter({ companyId: undefined })" />

    <AdminFailureAlert v-if="failure" class="mt-6" :failure="failure" subject="신고 목록" @retry="load" />
    <UiSkeleton v-else-if="!result" class="mt-6 h-64" role="status" aria-label="신고 목록을 불러오는 중" />
    <template v-else>
      <p class="mt-6 text-gray500-small" aria-live="polite" data-testid="total">총 {{ result.totalElements }}건</p>
      <div class="card-white-base mt-2 overflow-x-auto" :aria-busy="loading">
        <table class="w-full min-w-[44rem] text-left text-sm">
          <thead class="border-b border-gray200 text-gray500-small">
            <tr>
              <th class="px-4 py-3">신고</th>
              <th class="px-4 py-3">상태</th>
              <th class="px-4 py-3">대상</th>
              <th class="px-4 py-3">사유</th>
              <th class="px-4 py-3">접수</th>
              <th class="px-4 py-3">처리</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-gray200">
            <tr v-if="result.content.length === 0">
              <td colspan="6" class="px-4 py-10 text-center text-gray700-psm">조건에 맞는 신고가 없어요.</td>
            </tr>
            <tr v-for="row in result.content" :key="row.id" class="hover:bg-gray100" :data-testid="`report-${row.id}`">
              <td class="px-4 py-3">
                <RouterLink :to="`/admin/reports/${row.id}`" class="text-evergreen-a font-medium">신고 #{{ row.id }}</RouterLink>
              </td>
              <td class="px-4 py-3"><UiBadge :variant="reportStatusBadges[row.status]">{{ reportStatusLabels[row.status] }}</UiBadge></td>
              <td class="px-4 py-3 text-black">
                {{ reportTargetLabels[row.targetType] }} #{{ row.targetId }}
                <p v-if="row.companyName" class="text-gray500-small">{{ row.companyName }}</p>
              </td>
              <td class="px-4 py-3 text-gray700">{{ reportReasonLabels[row.reason] }}</td>
              <td class="px-4 py-3 text-gray500-small">{{ formatDateTime(row.createdAt) }}</td>
              <td class="px-4 py-3 text-gray500-small">{{ formatDateTime(row.handledAt) || '-' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <AdminPager :page="page" :total-pages="result.totalPages" label="신고 목록" @go="goPage" />
    </template>
  </section>
</template>
