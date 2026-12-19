<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { computed, ref } from 'vue'

import { fetchMyMatches, fetchProjectMatches, type MatchQuery } from '@/entities/moving-match'
import { fetchPartnerOptions, type PartnerOption } from '@/entities/partner'
import { historyFilters, MatchList } from '@/widgets/match-list'

/** 사용자의 매칭 이력. id가 있으면 그 워크스페이스, 없으면 내가 소유한 모든 워크스페이스다. */
const props = defineProps<{ id?: string }>()
const fetcher = computed(() => {
  const projectId = props.id
  return projectId ? (query: MatchQuery) => fetchProjectMatches(Number(projectId), query) : fetchMyMatches
})
const regions = ref<PartnerOption[]>([])
// 지역 이름을 못 읽어도 코드로 보여 준다.
fetchPartnerOptions().then((options) => { regions.value = options.regions }, () => undefined)
</script>

<template>
  <section aria-labelledby="match-history-title">
    <RouterLink :to="id ? `/work-spaces/${id}/quotes` : '/mypage'" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> {{ id ? '이사 견적' : '내 정보' }}
    </RouterLink>
    <h1 id="match-history-title" class="mt-4 text-black-h1">업체 매칭 이력</h1>
    <p class="mt-2 text-gray700-sub">
      {{ id ? '이 워크스페이스에서 고른 업체와 진행 상태예요.' : '내 워크스페이스에서 고른 업체와 진행 상태를 모두 모았어요.' }}
    </p>
    <MatchList
      class="mt-6"
      :fetcher="fetcher"
      :filters="historyFilters"
      :link-of="(match) => `/work-spaces/${match.projectId}/matches/${match.id}`"
      :regions="regions"
      empty-title="해당하는 매칭이 없어요"
      empty-description="받은 견적에서 업체를 고르면 여기에 보여요."
    >
      <template #actions="{ match }">
        <RouterLink
          v-if="match.state === 'COMPLETED'" :to="`/work-spaces/${match.projectId}/matches/${match.id}/review`"
          class="mt-2 inline-block text-evergreen-a" :aria-label="`${match.companyName} 리뷰 쓰기·보기`"
        >업체 리뷰 쓰기·보기</RouterLink>
      </template>
    </MatchList>
  </section>
</template>
