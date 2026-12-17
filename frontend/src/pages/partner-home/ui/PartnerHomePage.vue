<script setup lang="ts">
import { UiSkeleton } from '@naisa/ui'
import { computed } from 'vue'

import { businessStatusLabels, formatBusinessNumber, usePartnerProfileStore } from '@/entities/partner'

/** 업체 대시보드. 견적 요청·매칭은 이후 단계에서 이 화면에 더한다. */
const store = usePartnerProfileStore()
const profile = computed(() => store.profile)
const label = (codes: string[], options: { code: string; label: string }[] | undefined) =>
  codes.map((code) => options?.find((option) => option.code === code)?.label ?? code).join(', ') || '아직 설정하지 않았어요'
</script>

<template>
  <section aria-labelledby="partner-home-title">
    <h1 id="partner-home-title" class="text-black-h1">업체 대시보드</h1>
    <UiSkeleton v-if="!profile" class="mt-6 h-40" />
    <dl v-else class="card-white-base mt-6 grid gap-4 p-6 sm:grid-cols-2">
      <div><dt class="text-gray500-small">사업자등록번호</dt><dd class="text-black-p">{{ formatBusinessNumber(profile.businessNumber) }}</dd></div>
      <div><dt class="text-gray500-small">영업 상태</dt><dd class="text-black-p">{{ businessStatusLabels[profile.businessStatus] }}</dd></div>
      <div><dt class="text-gray500-small">서비스 지역</dt><dd class="text-black-p">{{ label(profile.regions, store.options?.regions) }}</dd></div>
      <div><dt class="text-gray500-small">이사 유형</dt><dd class="text-black-p">{{ label(profile.moveTypes, store.options?.moveTypes) }}</dd></div>
    </dl>
    <p class="mt-4 text-gray500-small">견적 요청 확인과 견적 제출은 다음 단계에서 열려요.</p>
  </section>
</template>
