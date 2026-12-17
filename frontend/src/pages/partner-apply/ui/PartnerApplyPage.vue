<script setup lang="ts">
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { approvalStatusLabels, missingLabels, usePartnerApplicationStore } from '@/entities/partner'
import {
  BusinessInfoForm,
  DocumentUploader,
  StartApplicationForm,
  SubmitApplicationButton,
} from '@/features/apply-partner'

/** 업체 가입 신청 작성·이어서 작성. 심사 중·승인된 신청은 상태 화면으로 보낸다. */
const router = useRouter()
const store = usePartnerApplicationStore()
const application = computed(() => store.application)
const notice = ref('')
void store.load()

watch(application, (current) => {
  if (current && !current.editable) void router.replace({ name: 'partner-status' })
})
</script>

<template>
  <section aria-labelledby="apply-title" class="mx-auto max-w-3xl">
    <div class="flex items-center gap-2">
      <UiBadge variant="role">이사업체 가입</UiBadge>
      <UiBadge v-if="application" variant="neutral">{{ approvalStatusLabels[application.approvalStatus] }}</UiBadge>
    </div>
    <h1 id="apply-title" class="mt-3 text-black-h1">이사업체 가입 신청</h1>
    <p class="mt-2 text-gray700-sub">
      업체명 → 사업자 정보 → 사업자등록증 순서로 등록하고 심사를 요청해 주세요. 작성한 내용은 저장되어 이어서 할 수 있어요.
    </p>

    <div v-if="store.status === 'loading' && !application" class="mt-6 grid gap-4" role="status" aria-label="신청서를 불러오는 중">
      <UiSkeleton class="h-40" />
    </div>
    <UiAlert v-else-if="store.status === 'error'" variant="danger" class="mt-6">
      신청서를 불러오지 못했어요. 연결 상태를 확인하고 다시 시도해 주세요.
      <template #action><UiButton size="sm" variant="dangerline" @click="store.load()">다시 시도</UiButton></template>
    </UiAlert>

    <StartApplicationForm v-else-if="!application" class="mt-6" />

    <div v-else class="mt-6 grid gap-4">
      <UiAlert v-if="application.approvalStatus === 'REJECTED'" variant="warning">
        반려 사유: {{ application.rejectionReason }} — 내용을 고친 뒤 다시 심사를 요청해 주세요.
      </UiAlert>

      <BusinessInfoForm :application="application" />
      <DocumentUploader :application="application" />

      <section class="card-white-base p-6" aria-labelledby="apply-submit-title">
        <h2 id="apply-submit-title" class="text-black-h3">심사 요청</h2>
        <p v-if="application.missing.length > 0" class="mt-2 text-gray700-psm">
          아직 필요한 항목: {{ application.missing.map((item) => missingLabels[item]).join(', ') }}
        </p>
        <p v-else class="mt-2 text-gray700-psm">모든 항목을 등록했어요. 심사는 보통 영업일 기준 1~2일 걸려요.</p>
        <UiAlert v-if="notice" variant="danger" class="mt-4">{{ notice }}</UiAlert>
        <SubmitApplicationButton
          class="mt-4"
          :disabled="application.missing.length > 0"
          @submitted="router.push({ name: 'partner-status' })"
          @failed="(message) => (notice = message)"
        />
      </section>
    </div>
  </section>
</template>
