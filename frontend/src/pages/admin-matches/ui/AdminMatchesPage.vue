<script setup lang="ts">
import { UiBadge, UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import { computed, useId } from 'vue'

import {
  AdminFailureAlert,
  AdminPager,
  AdminSearchForm,
  CompanyFilterNotice,
  fetchAdminMatches,
  type MatchBasis,
  pickOption,
  useAdminLoad,
  useAdminQuery,
  useCodeLabels,
} from '@/entities/admin'
import { type MatchState, matchStateBadges, matchStateLabels } from '@/entities/moving-match'
import { formatDateTime } from '@/entities/partner'
import { formatWon } from '@/entities/quote-offer'

/** 전체 매칭 현황. 관리자는 조회만 한다. */
const { text, page, common, filter, goPage } = useAdminQuery()
const codes = useCodeLabels()
const basisId = useId()

type Group = 'ALL' | 'WAITING' | 'CONFIRMED' | 'MOVING' | 'COMPLETED' | 'CANCELLED' | 'CLOSED'
/** 취소 협의 중인 매칭은 아직 확정 상태라 확정에 함께 보인다. */
const groups: { value: Group; label: string; states?: MatchState[] }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'WAITING', label: '수락 대기', states: ['PENDING'] },
  { value: 'CONFIRMED', label: '확정', states: ['CONFIRMED', 'CANCEL_PENDING'] },
  { value: 'MOVING', label: '진행', states: ['IN_PROGRESS'] },
  { value: 'COMPLETED', label: '완료', states: ['COMPLETED'] },
  { value: 'CANCELLED', label: '취소', states: ['CANCELLED'] },
  { value: 'CLOSED', label: '거절·만료', states: ['REJECTED', 'EXPIRED'] },
]
const basisLabels: Record<MatchBasis, string> = {
  SELECTED: '업체를 선택한 날',
  CONFIRMED: '확정한 날',
  COMPLETED: '완료한 날',
  CANCELLED: '취소한 날',
}
const bases = Object.keys(basisLabels) as MatchBasis[]

const group = computed<Group>({
  get: () => groups.find(({ value }) => value === text('state'))?.value ?? 'ALL',
  set: (value) => void filter({ state: value === 'ALL' ? undefined : value }),
})
const basis = computed<MatchBasis>({
  get: () => pickOption(text('basis'), bases) ?? 'SELECTED',
  set: (value) => void filter({ basis: value === 'SELECTED' ? undefined : value }),
})

const { data: result, failure, loading, load } = useAdminLoad(
  () => ({ ...common.value, basis: basis.value, state: groups.find(({ value }) => value === group.value)?.states }),
  fetchAdminMatches,
)
</script>

<template>
  <section aria-labelledby="admin-matches-title">
    <h1 id="admin-matches-title" class="text-black-h1">매칭 현황</h1>
    <p class="mt-2 text-gray700-sub">고객이 고른 업체와 이사 진행 상태를 조회해요.</p>
    <div class="mt-6 grid gap-3">
      <div class="max-w-full overflow-x-auto"><UiSegmentedControl v-model="group" label="매칭 상태" :options="groups" /></div>
      <div class="flex flex-wrap items-end gap-2">
        <div>
          <label :for="basisId" class="mb-1 block text-gray700-label">기간 기준</label>
          <select :id="basisId" v-model="basis" class="input-white-base w-40">
            <option v-for="value in bases" :key="value" :value="value">{{ basisLabels[value] }}</option>
          </select>
        </div>
        <AdminSearchForm
          :period-label="basisLabels[basis]" placeholder="업체명·번호"
          :from="common.from" :to="common.to" :q="common.q" @search="filter"
        />
      </div>
      <p v-if="basis !== 'SELECTED'" class="text-gray500-small">{{ basisLabels[basis] }}이 있는 매칭만 보여요.</p>
    </div>
    <CompanyFilterNotice v-if="common.companyId" :company-id="common.companyId" @clear="filter({ companyId: undefined })" />

    <AdminFailureAlert v-if="failure" class="mt-6" :failure="failure" subject="매칭 현황" @retry="load" />
    <UiSkeleton v-else-if="!result" class="mt-6 h-64" role="status" aria-label="매칭 현황을 불러오는 중" />
    <template v-else>
      <p class="mt-6 text-gray500-small" aria-live="polite" data-testid="total">총 {{ result.totalElements }}건</p>
      <div class="card-white-base mt-2 overflow-x-auto" :aria-busy="loading">
        <table class="w-full min-w-[52rem] text-left text-sm">
          <thead class="border-b border-gray200 text-gray500-small">
            <tr>
              <th class="px-4 py-3">매칭</th>
              <th class="px-4 py-3">상태</th>
              <th class="px-4 py-3">업체</th>
              <th class="px-4 py-3">이사</th>
              <th class="px-4 py-3">이사일</th>
              <th class="px-4 py-3 text-right">총액</th>
              <th class="px-4 py-3">최근 변경</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-gray200">
            <tr v-if="result.content.length === 0">
              <td colspan="7" class="px-4 py-10 text-center text-gray700-psm">조건에 맞는 매칭이 없어요.</td>
            </tr>
            <tr v-for="row in result.content" :key="row.id" class="hover:bg-gray100" :data-testid="`match-${row.id}`">
              <td class="px-4 py-3">
                <RouterLink :to="`/admin/matches/${row.id}`" class="text-evergreen-a font-medium">매칭 #{{ row.id }}</RouterLink>
                <p class="text-gray500-small">요청 #{{ row.requestId }}</p>
              </td>
              <td class="px-4 py-3"><UiBadge :variant="matchStateBadges[row.state]">{{ matchStateLabels[row.state] }}</UiBadge></td>
              <td class="px-4 py-3 text-black">{{ row.companyName }}</td>
              <td class="px-4 py-3 text-gray700">
                {{ codes.region(row.fromRegion) }} → {{ codes.region(row.toRegion) }}
                <p class="text-gray500-small">{{ codes.moveType(row.moveType) }}</p>
              </td>
              <td class="px-4 py-3 text-gray700">{{ row.moveDate }}</td>
              <td class="px-4 py-3 text-right text-gray700">{{ formatWon(row.totalWon) }}</td>
              <td class="px-4 py-3 text-gray500-small">{{ formatDateTime(row.updatedAt) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <AdminPager :page="page" :total-pages="result.totalPages" label="매칭 현황" @go="goPage" />
    </template>
  </section>
</template>
