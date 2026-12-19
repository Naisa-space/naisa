<script setup lang="ts">
import { fetchPartnerMatches } from '@/entities/moving-match'
import { usePartnerProfileStore } from '@/entities/partner'
import { historyFilters, MatchList } from '@/widgets/match-list'

/** 우리 업체의 매칭 이력. 거절·취소·만료와 완료한 이사까지 모두 보여 준다. */
const store = usePartnerProfileStore()
</script>

<template>
  <section aria-labelledby="partner-history-title">
    <h1 id="partner-history-title" class="text-black-h1">매칭 이력</h1>
    <p class="mt-2 text-gray700-sub">최근에 바뀐 순서로 보여요.</p>
    <MatchList
      class="mt-6"
      :fetcher="fetchPartnerMatches"
      :filters="historyFilters"
      :link-of="(match) => `/partner/console/matches/${match.id}`"
      :regions="store.options?.regions"
      empty-title="해당하는 매칭이 없어요"
      empty-description="고객이 우리 견적을 고르면 여기에 쌓여요."
    />
  </section>
</template>
