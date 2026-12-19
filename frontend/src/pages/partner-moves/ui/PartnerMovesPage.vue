<script setup lang="ts">
import { fetchPartnerMatches } from '@/entities/moving-match'
import { usePartnerProfileStore } from '@/entities/partner'
import { MatchList } from '@/widgets/match-list'

/** 확정된 고객과 이사 일정. 이사일이 가까운 순이다. 연락처와 주소는 상세에서만 보인다. */
const store = usePartnerProfileStore()
</script>

<template>
  <section aria-labelledby="partner-moves-title">
    <h1 id="partner-moves-title" class="text-black-h1">이사 일정</h1>
    <p class="mt-2 text-gray700-sub">확정된 이사를 이사일 순으로 보여요. 고객 연락처와 상세 주소는 상세에서 확인해 주세요.</p>
    <MatchList
      class="mt-6"
      :fetcher="fetchPartnerMatches"
      :filters="[
        { value: 'ALL', label: '전체', states: ['CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS'] },
        { value: 'CONFIRMED', label: '이사 예정', states: ['CONFIRMED'] },
        { value: 'CANCEL_PENDING', label: '취소 협의 중', states: ['CANCEL_PENDING'] },
        { value: 'IN_PROGRESS', label: '진행 중', states: ['IN_PROGRESS'] },
      ]"
      sort="MOVE_DATE"
      :link-of="(match) => `/partner/console/matches/${match.id}`"
      :regions="store.options?.regions"
      empty-title="해당하는 이사 일정이 없어요"
      empty-description="받은 매칭 요청을 수락하면 여기에 보여요."
    />
  </section>
</template>
