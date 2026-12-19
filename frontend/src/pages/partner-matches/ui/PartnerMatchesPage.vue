<script setup lang="ts">
import { fetchPartnerMatches } from '@/entities/moving-match'
import { usePartnerProfileStore } from '@/entities/partner'
import { MatchList } from '@/widgets/match-list'

/** 고객이 우리 업체를 골라 답을 기다리는 매칭 */
const store = usePartnerProfileStore()
</script>

<template>
  <section aria-labelledby="partner-matches-title">
    <h1 id="partner-matches-title" class="text-black-h1">받은 매칭 요청</h1>
    <p class="mt-2 text-gray700-sub">고객이 우리 견적을 골랐어요. 견적 유효기간 안에 수락하거나 거절해 주세요.</p>
    <MatchList
      class="mt-6"
      :fetcher="fetchPartnerMatches"
      :filters="[{ value: 'PENDING', label: '수락 대기', states: ['PENDING'] }]"
      :link-of="(match) => `/partner/console/matches/${match.id}`"
      :regions="store.options?.regions"
      empty-title="답을 기다리는 매칭 요청이 없어요"
      empty-description="고객이 우리 견적을 고르면 여기에 보여요."
    />
  </section>
</template>
