<script setup lang="ts">
import { CalendarCheck, ClipboardList, FileText, Handshake } from '@lucide/vue'
import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'

import { fetchPartnerMatches } from '@/entities/moving-match'
import { businessStatusLabels, formatBusinessNumber, usePartnerProfileStore } from '@/entities/partner'
import { fetchPartnerOffers, fetchPartnerRequests } from '@/entities/quote-offer'

/** 업체 대시보드. 새로 들어온 요청과 제출한 견적 수를 보여 주고 각 목록으로 보낸다. */
const store = usePartnerProfileStore()
const profile = computed(() => store.profile)
const label = (codes: string[], options: { code: string; label: string }[] | undefined) =>
  codes.map((code) => options?.find((option) => option.code === code)?.label ?? code).join(', ') || '아직 설정하지 않았어요'

const counts = ref<{ requests: number; offers: number; matches: number; moves: number } | null>(null)
const failed = ref(false)

async function loadCounts(): Promise<void> {
  failed.value = false
  try {
    const [requests, offers, matches, moves] = await Promise.all([
      fetchPartnerRequests({ size: 1 }),
      fetchPartnerOffers({ state: 'VALID', size: 1 }),
      fetchPartnerMatches({ state: ['PENDING'], size: 1 }),
      fetchPartnerMatches({ state: ['CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS'], size: 1 }),
    ])
    counts.value = { requests: requests.totalElements, offers: offers.totalElements, matches: matches.totalElements, moves: moves.totalElements }
  } catch {
    failed.value = true
  }
}
// 이용 정지 업체는 견적 기능을 쓸 수 없어 부르지 않는다.
watch(() => profile.value?.serviceStatus, (status) => { if (status === 'ACTIVE') void loadCounts() }, { immediate: true })

const cards = computed(() => [
  { to: '/partner/console/matches', label: '받은 매칭 요청', hint: '고객이 수락을 기다려요', icon: Handshake, count: counts.value?.matches },
  { to: '/partner/console/moves', label: '이사 일정', hint: '확정된 이사와 현장 정보를 확인해요', icon: CalendarCheck, count: counts.value?.moves },
  { to: '/partner/console/requests', label: '신규 견적 요청', hint: '지금 견적을 낼 수 있어요', icon: ClipboardList, count: counts.value?.requests },
  { to: '/partner/console/offers', label: '유효한 제출 견적', hint: '수정·철회와 상태를 확인해요', icon: FileText, count: counts.value?.offers },
])
</script>

<template>
  <section aria-labelledby="partner-home-title">
    <h1 id="partner-home-title" class="text-black-h1">업체 대시보드</h1>
    <UiSkeleton v-if="!profile" class="mt-6 h-40" />
    <template v-else>
      <template v-if="profile.serviceStatus === 'ACTIVE'">
        <UiAlert v-if="failed" variant="danger" class="mt-6">
          견적 현황을 불러오지 못했어요.
          <template #action><UiButton size="sm" variant="dangerline" @click="loadCounts">다시 시도</UiButton></template>
        </UiAlert>
        <div class="mt-6 grid gap-4 sm:grid-cols-2">
          <RouterLink v-for="card in cards" :key="card.to" :to="card.to" class="card-white-base flex items-center gap-4 p-5 hover:bg-gray100">
            <component :is="card.icon" class="size-6 text-evergreen" aria-hidden="true" />
            <span class="min-w-0 flex-1">
              <span class="block text-black-h4">{{ card.label }}</span>
              <span class="block text-gray500-small">{{ card.hint }}</span>
            </span>
            <strong class="text-black-h2">{{ card.count === undefined ? '-' : `${card.count}건` }}</strong>
          </RouterLink>
        </div>
        <UiAlert v-if="profile.businessStatus === 'PAUSED'" variant="warning" class="mt-4">휴업 중에는 새 견적 요청을 받지 않아요.</UiAlert>
        <UiAlert v-else-if="profile.regions.length === 0" variant="warning" class="mt-4">
          서비스 지역을 설정해야 견적 요청을 받을 수 있어요.
          <template #action><RouterLink :to="{ name: 'partner-settings' }" class="text-evergreen-a">설정하기</RouterLink></template>
        </UiAlert>
      </template>
      <dl class="card-white-base mt-4 grid gap-4 p-6 sm:grid-cols-2">
        <div><dt class="text-gray500-small">사업자등록번호</dt><dd class="text-black-p">{{ formatBusinessNumber(profile.businessNumber) }}</dd></div>
        <div><dt class="text-gray500-small">영업 상태</dt><dd class="text-black-p">{{ businessStatusLabels[profile.businessStatus] }}</dd></div>
        <div><dt class="text-gray500-small">서비스 지역</dt><dd class="text-black-p">{{ label(profile.regions, store.options?.regions) }}</dd></div>
        <div><dt class="text-gray500-small">이사 유형</dt><dd class="text-black-p">{{ label(profile.moveTypes, store.options?.moveTypes) }}</dd></div>
      </dl>
    </template>
  </section>
</template>
