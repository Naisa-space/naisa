<script setup lang="ts">
import { CircleCheck, Clock, FilePen, TriangleAlert } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { computed, ref, watch } from 'vue'

import {
  approvalStatusLabels,
  formatDateTime,
  missingLabels,
  usePartnerApplicationStore,
} from '@/entities/partner'
import { useAuthStore } from '@/entities/user'

/**
 * 내 업체 가입 신청 상태. 서버 상태를 그대로 보여 준다.
 * 승인됐는데 화면의 역할이 아직 USER면 기존 토큰 갱신 흐름으로 최신 역할(PARTNER)을 받아 온다.
 */
const store = usePartnerApplicationStore()
const auth = useAuthStore()
const application = computed(() => store.application)
const refreshingRole = ref(false)
const roleRefreshFailed = ref(false)
const rechecking = ref(false)
void store.load()

const historyLabels = { SUBMITTED: '제출', APPROVED: '승인', REJECTED: '반려' } as const

const isPartner = computed(() => auth.user?.role === 'PARTNER')

async function syncRole(): Promise<void> {
  if (refreshingRole.value || isPartner.value) return
  refreshingRole.value = true
  roleRefreshFailed.value = false
  const user = await auth.refreshUser()
  roleRefreshFailed.value = user?.role !== 'PARTNER'
  refreshingRole.value = false
}

async function recheck(): Promise<void> {
  rechecking.value = true
  await store.load()
  rechecking.value = false
}

watch(
  () => application.value?.approvalStatus,
  (status) => {
    if (status === 'APPROVED') void syncRole()
  },
  { immediate: true },
)
</script>

<template>
  <section aria-labelledby="status-title" class="mx-auto max-w-3xl">
    <UiBadge variant="role">이사업체 가입</UiBadge>
    <h1 id="status-title" class="mt-3 text-black-h1">가입 신청 상태</h1>

    <div v-if="store.status === 'loading' && !application" class="mt-6" role="status" aria-label="상태를 불러오는 중">
      <UiSkeleton class="h-40" />
    </div>
    <UiAlert v-else-if="store.status === 'error'" variant="danger" class="mt-6">
      상태를 불러오지 못했어요. 연결 상태를 확인하고 다시 시도해 주세요.
      <template #action><UiButton size="sm" variant="dangerline" @click="store.load()">다시 시도</UiButton></template>
    </UiAlert>

    <div v-else-if="!application" class="card-white-base mt-6 px-6 py-12">
      <UiEmptyState :image="characterClipboard" title="아직 가입 신청이 없어요" description="사업자 정보와 증빙을 등록해 신청을 시작해 보세요.">
        <RouterLink :to="{ name: 'partner-apply' }" class="btn btn-md btn-evergreen-primary">가입 신청하기</RouterLink>
      </UiEmptyState>
    </div>

    <article v-else class="card-white-base mt-6 grid gap-4 p-6" aria-live="polite">
      <header class="flex flex-wrap items-center gap-3">
        <FilePen v-if="application.approvalStatus === 'DRAFT'" class="size-7 text-gray500" aria-hidden="true" />
        <Clock v-else-if="application.approvalStatus === 'PENDING'" class="size-7 text-orange700-warning" aria-hidden="true" />
        <TriangleAlert v-else-if="application.approvalStatus === 'REJECTED'" class="size-7 text-red600-error" aria-hidden="true" />
        <CircleCheck v-else class="size-7 text-evergreen" aria-hidden="true" />
        <div>
          <p class="text-black-h2" data-testid="approval-status">{{ approvalStatusLabels[application.approvalStatus] }}</p>
          <p class="text-gray500-small">{{ application.name }}</p>
        </div>
      </header>

      <template v-if="application.approvalStatus === 'DRAFT'">
        <p class="text-gray700-psm">
          아직 심사를 요청하지 않았어요.
          <template v-if="application.missing.length > 0">
            남은 항목: {{ application.missing.map((item) => missingLabels[item]).join(', ') }}
          </template>
        </p>
        <RouterLink :to="{ name: 'partner-apply' }" class="btn btn-md btn-evergreen-primary justify-self-start">이어서 작성하기</RouterLink>
      </template>

      <template v-else-if="application.approvalStatus === 'PENDING'">
        <p class="text-gray700-psm">
          {{ formatDateTime(application.submittedAt) }}에 심사를 요청했어요. 운영팀이 사업자 정보와 증빙을 확인하고 있어요.
        </p>
        <UiButton class="justify-self-start" variant="outline" :loading="rechecking" loading-text="확인 중…" @click="recheck">
          심사 결과 다시 확인
        </UiButton>
      </template>

      <template v-else-if="application.approvalStatus === 'REJECTED'">
        <UiAlert variant="danger">
          <strong>반려 사유</strong><br />{{ application.rejectionReason }}
        </UiAlert>
        <p class="text-gray700-psm">{{ formatDateTime(application.reviewedAt) }}에 반려됐어요. 내용을 고쳐 다시 신청할 수 있어요.</p>
        <RouterLink
          v-if="application.resubmittable"
          :to="{ name: 'partner-apply' }"
          class="btn btn-md btn-evergreen-primary justify-self-start"
        >정보 고쳐 다시 신청하기</RouterLink>
      </template>

      <template v-else>
        <p class="text-gray700-psm">{{ formatDateTime(application.reviewedAt) }}에 승인됐어요. 업체 전용 화면에서 프로필과 서비스 지역을 설정해 주세요.</p>
        <UiAlert v-if="application.serviceStatus === 'SUSPENDED'" variant="warning">
          서비스 이용이 정지된 상태예요. 업체 화면은 볼 수 있지만 정보를 바꿀 수 없어요.
        </UiAlert>
        <p v-if="refreshingRole" class="text-gray500-small" role="status">업체 권한을 반영하는 중…</p>
        <UiAlert v-else-if="roleRefreshFailed" variant="warning">
          업체 권한을 아직 반영하지 못했어요.
          <template #action><UiButton size="sm" variant="outline" @click="syncRole">다시 시도</UiButton></template>
        </UiAlert>
        <RouterLink v-if="isPartner" to="/partner/console" class="btn btn-md btn-evergreen-primary justify-self-start">
          업체 관리로 이동
        </RouterLink>
      </template>
    </article>

    <section v-if="application && application.reviewHistory.length > 0" class="card-white-base mt-4 p-6" aria-labelledby="review-history-title">
      <h2 id="review-history-title" class="text-black-h3">검토 이력</h2>
      <ol class="mt-3 grid gap-2">
        <li v-for="(event, index) in application.reviewHistory" :key="index" class="flex flex-wrap gap-2 text-gray700-psm">
          <UiBadge :variant="event.type === 'REJECTED' ? 'danger' : event.type === 'APPROVED' ? 'confirmed' : 'neutral'">
            {{ historyLabels[event.type] }}
          </UiBadge>
          <span>{{ formatDateTime(event.createdAt) }}</span>
          <span v-if="event.reason" class="w-full">사유: {{ event.reason }}</span>
        </li>
      </ol>
    </section>
  </section>
</template>
