<script setup lang="ts">
import { UiSkeleton } from '@naisa/ui'
import { computed } from 'vue'

import { AdminFailureAlert, AdminSearchForm, fetchVisitStats, useAdminLoad, useAdminQuery } from '@/entities/admin'

/** 실제 사용자가 사이트에 들어왔는지 보는 방문자 통계. 오늘 값은 지금까지, 지난날은 하루가 끝난 뒤 저장한 값이다. */
const MAX_DAYS = 366
const { common, filter } = useAdminQuery()
const { data: stats, failure, loading, load } = useAdminLoad(
  () => ({ from: common.value.from, to: common.value.to }),
  fetchVisitStats,
)

const number = (value: number | null | undefined) =>
  typeof value === 'number' ? value.toLocaleString('ko-KR') : '-'

const todayCards = computed(() => {
  const today = stats.value?.today
  if (!today) return []
  return [
    { key: 'visitorCount', label: '오늘 방문자', value: today.visitorCount, note: '같은 사람은 하루 한 번' },
    { key: 'memberVisitorCount', label: '그중 로그인한 회원', value: today.memberVisitorCount, note: '' },
    { key: 'newVisitorCount', label: '오늘 처음 온 방문자', value: today.newVisitorCount, note: '' },
    { key: 'signupCount', label: '오늘 가입', value: today.signupCount, note: '' },
    { key: 'cumulativeVisitorCount', label: '누적 방문자', value: today.cumulativeVisitorCount, note: '#177 배포 뒤부터' },
    { key: 'cumulativeUserCount', label: '누적 회원', value: today.cumulativeUserCount, note: '지금까지 만든 계정' },
  ]
})

/** 최근 날짜가 위로 */
const days = computed(() => [...(stats.value?.days ?? [])].sort((a, b) => b.statDate.localeCompare(a.statDate)))
</script>

<template>
  <section aria-labelledby="admin-visits-title">
    <h1 id="admin-visits-title" class="text-black-h1">방문자 통계</h1>
    <p class="mt-2 text-gray700-psm">실제 사용자가 사이트에 들어왔는지 확인해요. 날짜는 한국 날짜예요.</p>

    <AdminFailureAlert v-if="failure" class="mt-6" :failure="failure" subject="방문자 통계" @retry="load" />
    <div v-else-if="!stats" class="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-3" role="status" aria-label="방문자 통계를 불러오는 중">
      <UiSkeleton v-for="index in 6" :key="index" class="h-28" />
    </div>
    <template v-else>
      <h2 class="mt-6 text-black-h3" data-testid="today-date">오늘 {{ stats.today.date }} 지금까지</h2>
      <ul class="mt-3 grid gap-4 sm:grid-cols-2 lg:grid-cols-3" :aria-busy="loading">
        <li v-for="card in todayCards" :key="card.key" class="card-white-base p-5" :data-testid="card.key">
          <p class="text-gray700-label">{{ card.label }}</p>
          <p class="mt-2 text-black-h1">{{ number(card.value) }}</p>
          <p v-if="card.note" class="text-gray500-small">{{ card.note }}</p>
        </li>
      </ul>

      <h2 class="mt-10 text-black-h3">날짜별 기록</h2>
      <AdminSearchForm
        class="mt-3" period-label="기간 (한국 날짜)" :max-days="MAX_DAYS"
        :from="common.from" :to="common.to" @search="filter"
      />
      <div class="card-white-base mt-4 overflow-x-auto" :aria-busy="loading">
        <table class="w-full min-w-[44rem] text-right text-sm">
          <thead class="border-b border-gray200 text-gray500-small">
            <tr>
              <th scope="col" class="px-4 py-3 text-left">날짜</th>
              <th scope="col" class="px-4 py-3">방문자</th>
              <th scope="col" class="px-4 py-3">회원 방문자</th>
              <th scope="col" class="px-4 py-3">신규 방문자</th>
              <th scope="col" class="px-4 py-3">누적 방문자</th>
              <th scope="col" class="px-4 py-3">가입</th>
              <th scope="col" class="px-4 py-3">누적 회원</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-gray200">
            <tr v-if="days.length === 0">
              <td colspan="7" class="px-4 py-10 text-center text-gray700-psm">
                아직 저장된 날이 없어요. 하루 기록은 다음 날 0시 5분에 저장돼요.
              </td>
            </tr>
            <tr v-for="day in days" :key="day.statDate" :data-testid="`day-${day.statDate}`">
              <th scope="row" class="px-4 py-3 text-left font-medium text-black">{{ day.statDate }}</th>
              <td class="px-4 py-3 font-semibold text-black">{{ number(day.visitorCount) }}</td>
              <td class="px-4 py-3 text-gray700">{{ number(day.memberVisitorCount) }}</td>
              <td class="px-4 py-3 text-gray700">{{ number(day.newVisitorCount) }}</td>
              <td class="px-4 py-3 text-gray700">{{ number(day.cumulativeVisitorCount) }}</td>
              <td class="px-4 py-3 text-gray700">{{ number(day.signupCount) }}</td>
              <td class="px-4 py-3 text-gray700">{{ number(day.cumulativeUserCount) }}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <section class="card-white-base mt-6 p-6" aria-labelledby="visits-basis-title">
        <h2 id="visits-basis-title" class="text-black-h3">이렇게 세요</h2>
        <ul class="mt-3 grid list-disc gap-1 pl-5 text-gray700-psm">
          <li>화면이 열릴 때 하루 한 번 세요. 로그인 전에는 브라우저마다, 로그인하면 회원마다 한 명이에요.</li>
          <li>같은 사람도 다른 기기·브라우저, 로그인 전과 후는 따로 셀 수 있어요. 검색 로봇은 대부분 빠져요.</li>
          <li>누구인지 알 수 없도록 해시만 저장해요. IP·브라우저 정보는 남기지 않아요.</li>
          <li>지난날 기록은 매일 0시 5분에 저장돼요. 화면을 다시 열면 오늘 값이 새로 계산돼요.</li>
        </ul>
      </section>
    </template>
  </section>
</template>
