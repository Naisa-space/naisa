<script setup lang="ts">
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { computed } from 'vue'

import { approvalStatusLabels, usePartnerApplicationStore } from '@/entities/partner'

/** 내 업체 가입 신청 상태 */
const store = usePartnerApplicationStore()
const application = computed(() => store.application)
void store.load()
</script>

<template>
  <section aria-labelledby="status-title" class="mx-auto max-w-3xl">
    <UiBadge variant="role">이사업체 가입</UiBadge>
    <h1 id="status-title" class="mt-3 text-black-h1">가입 신청 상태</h1>
    <div v-if="store.status === 'loading' && !application" class="mt-6" role="status" aria-label="상태를 불러오는 중">
      <UiSkeleton class="h-32" />
    </div>
    <UiAlert v-else-if="store.status === 'error'" variant="danger" class="mt-6">
      상태를 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="store.load()">다시 시도</UiButton></template>
    </UiAlert>
    <div v-else-if="application" class="card-white-base mt-6 p-6">
      <p class="text-black-h2">{{ approvalStatusLabels[application.approvalStatus] }}</p>
    </div>
  </section>
</template>
