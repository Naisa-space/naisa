<script setup lang="ts">
import { UiAlert } from '@naisa/ui'
import { onMounted, ref } from 'vue'

import { fetchPartnerOptions, type PartnerOptions } from '@/entities/partner'

import {
  parkingLabels,
  preferredTimeLabels,
  type QuoteRequest,
  quoteMissingLabels,
} from '@/entities/quote-request'

/** 6단계: 최종 확인. 저장된 서버 값을 그대로 보여 주고 빠진 항목을 알린다. */
defineProps<{ request: QuoteRequest }>()
const options = ref<PartnerOptions | null>(null)
onMounted(async () => {
  try {
    options.value = await fetchPartnerOptions()
  } catch {
    options.value = null
  }
})
/** 서버 코드를 표시 이름으로. 목록을 못 읽으면 코드를 그대로 보여 준다. */
const nameOf = (list: 'regions' | 'moveTypes' | 'serviceOptions', code: string | null) =>
  code === null ? '-' : options.value?.[list].find((option) => option.code === code)?.label ?? code
const floor = (value: number | null) => (value === null ? '-' : value < 0 ? `지하 ${-value}층` : `${value}층`)
</script>

<template>
  <div class="grid gap-4">
    <UiAlert v-if="request.missing.length > 0" variant="warning" data-testid="review-missing">
      아직 필요한 항목: {{ request.missing.map((item) => quoteMissingLabels[item]).join(', ') }}
    </UiAlert>
    <dl class="grid gap-4 text-gray700-psm sm:grid-cols-2">
      <div v-for="[label, place, condition] in [
        ['출발지', request.origin, request.originCondition],
        ['도착지', request.destination, request.destinationCondition],
      ] as const" :key="label" class="rounded-input border border-gray200 p-4">
        <dt class="text-black-h4">{{ label }}</dt>
        <dd class="mt-1">{{ place.address ?? '주소 없음' }} {{ place.addressDetail ?? '' }}</dd>
        <dd class="text-gray500-small">우편번호 {{ place.postalCode ?? '-' }} · 지역 {{ nameOf('regions', place.regionCode) }}</dd>
        <dd class="mt-1">
          {{ floor(condition.floor) }} · 엘리베이터 {{ condition.elevator === null ? '-' : condition.elevator ? '있음' : '없음' }} ·
          {{ condition.parking ? parkingLabels[condition.parking] : '주차 -' }}
        </dd>
      </div>
      <div class="rounded-input border border-gray200 p-4">
        <dt class="text-black-h4">일정</dt>
        <dd class="mt-1">{{ request.schedule.moveDate ?? '-' }} · {{ request.schedule.preferredTime ? preferredTimeLabels[request.schedule.preferredTime] : '-' }}</dd>
      </div>
      <div class="rounded-input border border-gray200 p-4">
        <dt class="text-black-h4">이사 유형·서비스</dt>
        <dd class="mt-1">
          {{ nameOf('moveTypes', request.services.moveType) }} ·
          {{ request.services.serviceOptions.map((code) => nameOf('serviceOptions', code)).join(', ') || '부가 서비스 없음' }}
        </dd>
        <dd v-if="request.memo" class="text-gray500-small">요청 사항: {{ request.memo }}</dd>
      </div>
      <div class="rounded-input border border-gray200 p-4 sm:col-span-2">
        <dt class="text-black-h4">첨부</dt>
        <dd class="mt-1">이삿짐 {{ request.includeInventory ? '첨부' : '첨부 안 함' }} · 배치도 {{ request.attachLayout ? '첨부' : '첨부 안 함' }}</dd>
      </div>
    </dl>
  </div>
</template>
