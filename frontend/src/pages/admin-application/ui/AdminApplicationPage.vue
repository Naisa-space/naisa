<script setup lang="ts">
import { ArrowLeft, Download, FileText } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { ref, watch } from 'vue'

import {
  downloadApplicationDocument,
  fetchApplicationDetail,
  type ReviewDetail,
  reviewEventLabels,
} from '@/entities/admin'
import {
  approvalStatusLabels,
  documentTypeLabels,
  formatBusinessNumber,
  formatDateTime,
  formatFileSize,
  type PartnerDocument,
} from '@/entities/partner'
import { ReviewActions } from '@/features/review-partner-application'

/** 업체 가입 신청 상세. 증빙은 관리자 권한을 서버가 다시 확인한 뒤 받는다. */
const props = defineProps<{ companyId: string }>()
const detail = ref<ReviewDetail | null>(null)
const failed = ref<'NOT_FOUND' | 'ERROR' | null>(null)
const downloadError = ref('')
const notice = ref('')

/** 승인·반려 뒤에는 서버의 최신 상태·이력을 다시 읽는다. */
function afterReview(message: string): void {
  notice.value = message
  void load()
}

async function load(): Promise<void> {
  failed.value = null
  try {
    detail.value = await fetchApplicationDetail(Number(props.companyId))
  } catch (error) {
    failed.value = (error as { status?: number }).status === 404 ? 'NOT_FOUND' : 'ERROR'
  }
}
watch(() => props.companyId, load, { immediate: true })

async function download(document: PartnerDocument): Promise<void> {
  downloadError.value = ''
  try {
    const url = URL.createObjectURL(await downloadApplicationDocument(Number(props.companyId), document.id))
    Object.assign(window.document.createElement('a'), { href: url, download: document.originalName }).click()
    setTimeout(() => URL.revokeObjectURL(url), 1000)
  } catch {
    downloadError.value = '증빙을 받지 못했어요. 권한이나 파일 상태를 확인해 주세요.'
  }
}
</script>

<template>
  <section aria-labelledby="admin-application-title">
    <RouterLink to="/admin/applications" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 신청 목록
    </RouterLink>

    <UiAlert v-if="failed === 'NOT_FOUND'" variant="info" class="mt-6">신청을 찾을 수 없어요. 작성 중인 신청은 보이지 않아요.</UiAlert>
    <UiAlert v-else-if="failed" variant="danger" class="mt-6">
      신청을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!detail" class="mt-6 h-80" />

    <template v-else>
      <header class="mt-4 flex flex-wrap items-center gap-3">
        <h1 id="admin-application-title" class="text-black-h1">{{ detail.application.name }}</h1>
        <UiBadge :variant="detail.application.approvalStatus === 'APPROVED' ? 'confirmed'
          : detail.application.approvalStatus === 'REJECTED' ? 'danger' : 'planned'" data-testid="review-status">
          {{ approvalStatusLabels[detail.application.approvalStatus] }}
        </UiBadge>
      </header>
      <UiAlert v-if="notice" variant="success" class="mt-4">{{ notice }}</UiAlert>
      <ReviewActions
        v-if="detail.application.approvalStatus === 'PENDING'"
        :company-id="detail.application.id"
        :company-name="detail.application.name"
        @changed="afterReview"
      />
      <p v-else-if="detail.application.approvalStatus === 'REJECTED'" class="mt-2 text-gray700-psm">
        신청자가 보완해 다시 제출하면 승인 대기로 돌아와요.
      </p>

      <div class="mt-6 grid gap-4 lg:grid-cols-2">
        <section class="card-white-base p-6" aria-labelledby="business-title">
          <h2 id="business-title" class="text-black-h3">사업자 정보</h2>
          <dl class="mt-3 grid gap-2 text-gray700-psm">
            <div><dt class="text-gray500-small">사업자등록번호</dt><dd>{{ formatBusinessNumber(detail.application.businessNumber) }}</dd></div>
            <div><dt class="text-gray500-small">대표자</dt><dd>{{ detail.application.representativeName }}</dd></div>
            <div><dt class="text-gray500-small">연락처</dt><dd>{{ detail.application.phone }}</dd></div>
            <div><dt class="text-gray500-small">사업장 주소</dt><dd>{{ detail.application.businessAddress }}</dd></div>
            <div v-if="detail.application.introduction"><dt class="text-gray500-small">소개</dt><dd>{{ detail.application.introduction }}</dd></div>
          </dl>
        </section>
        <section class="card-white-base p-6" aria-labelledby="applicant-title">
          <h2 id="applicant-title" class="text-black-h3">신청 회원</h2>
          <dl class="mt-3 grid gap-2 text-gray700-psm">
            <div><dt class="text-gray500-small">이름</dt><dd>{{ detail.applicant.displayName }} (#{{ detail.applicant.id }})</dd></div>
            <div><dt class="text-gray500-small">이메일</dt><dd>{{ detail.applicant.email ?? '없음' }}</dd></div>
            <div><dt class="text-gray500-small">서비스 역할</dt><dd>{{ detail.applicant.role }}</dd></div>
          </dl>
        </section>
      </div>

      <section class="card-white-base mt-4 p-6" aria-labelledby="documents-title">
        <h2 id="documents-title" class="text-black-h3">증빙 (비공개)</h2>
        <ul class="mt-3 divide-y divide-gray200">
          <li v-for="document in detail.application.documents" :key="document.id" class="flex items-center gap-3 py-2">
            <FileText class="size-5 text-gray500" aria-hidden="true" />
            <span class="min-w-0 flex-1 truncate text-black-psm">{{ document.originalName }}</span>
            <UiBadge variant="neutral">{{ documentTypeLabels[document.type] }}</UiBadge>
            <span class="text-gray500-small">{{ formatFileSize(document.sizeBytes) }}</span>
            <UiButton size="sm" variant="ghost" :aria-label="`${document.originalName} 받기`" @click="download(document)">
              <Download class="size-4" aria-hidden="true" />
            </UiButton>
          </li>
        </ul>
        <UiAlert v-if="downloadError" variant="danger" class="mt-3">{{ downloadError }}</UiAlert>
      </section>

      <section class="card-white-base mt-4 p-6" aria-labelledby="history-title">
        <h2 id="history-title" class="text-black-h3">검토 이력</h2>
        <ol class="mt-3 grid gap-2">
          <li v-for="event in detail.history" :key="event.id" class="flex flex-wrap gap-2 text-gray700-psm">
            <UiBadge :variant="event.eventType === 'REJECTED' ? 'danger' : event.eventType === 'APPROVED' ? 'confirmed' : 'neutral'">
              {{ reviewEventLabels[event.eventType] }}
            </UiBadge>
            <span>{{ formatDateTime(event.createdAt) }}</span>
            <span class="text-gray500-small">처리 #{{ event.actorId }}</span>
            <span v-if="event.reason" class="w-full text-black-psm">사유: {{ event.reason }}</span>
          </li>
        </ol>
      </section>
    </template>
  </section>
</template>
