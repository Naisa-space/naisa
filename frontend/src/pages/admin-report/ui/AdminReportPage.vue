<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiSkeleton } from '@naisa/ui'
import { reactive, ref, watch } from 'vue'

import {
  AdminFailureAlert,
  type AdminReportDetail,
  auditActionLabels,
  fetchAdminReport,
  reportReasonLabels,
  reportStatusBadges,
  reportStatusLabels,
  reportTargetLabels,
  useAdminLoad,
} from '@/entities/admin'
import { formatDateTime } from '@/entities/partner'
import { HandleReportButton, HideReviewButton } from '@/features/handle-report'

/** 신고 상세와 처리. 리뷰 숨김과 이용 정지는 신고 처리와 따로 하고, 그 내용을 처리 사유에 적는다. */
const props = defineProps<{ reportId: string }>()
const { data: report, failure, load, set } = useAdminLoad(() => Number(props.reportId), fetchAdminReport, true)
/** 처리와 숨김이 함께 쓴다. 하나가 끝나기 전에는 다른 조치도 시작할 수 없다. */
const lock = reactive({ busy: false })
const notice = ref<{ text: string; variant: 'success' | 'warning' } | null>(null)
watch(() => props.reportId, () => { notice.value = null })

function handled(result: AdminReportDetail): void {
  if (result.id !== Number(props.reportId)) return
  set(result)
  notice.value = { text: `신고를 ‘${reportStatusLabels[result.status]}’(으)로 처리했어요.`, variant: 'success' }
}
/** 숨김 시각과 이력은 서버에서 다시 읽는다. */
function refresh(text: string, variant: 'success' | 'warning'): void {
  notice.value = { text, variant }
  void load()
}
</script>

<template>
  <section aria-labelledby="admin-report-title">
    <RouterLink to="/admin/reports" class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen">
      <ArrowLeft class="size-4" aria-hidden="true" /> 신고 목록
    </RouterLink>
    <UiAlert v-if="notice" :variant="notice.variant" class="mt-4" role="status" data-testid="report-notice">{{ notice.text }}</UiAlert>
    <AdminFailureAlert v-if="failure" class="mt-6" :failure="failure" subject="신고" @retry="load" />
    <UiSkeleton v-else-if="!report" class="mt-6 h-80" role="status" aria-label="신고를 불러오는 중" />
    <template v-else>
      <header class="mt-4 flex flex-wrap items-center gap-3">
        <h1 id="admin-report-title" class="text-black-h1">신고 #{{ report.id }}</h1>
        <UiBadge :variant="reportStatusBadges[report.status]" data-testid="report-status">{{ reportStatusLabels[report.status] }}</UiBadge>
        <HandleReportButton
          v-if="report.status === 'RECEIVED'" :lock="lock" :report-id="report.id"
          @handled="handled" @stale="refresh($event, 'warning')"
        />
      </header>

      <div class="mt-6 grid gap-4 lg:grid-cols-2">
        <section class="card-white-base p-6" aria-labelledby="report-info-title">
          <h2 id="report-info-title" class="text-black-h3">신고 내용</h2>
          <dl class="mt-3 grid gap-2 text-gray700-psm">
            <div><dt class="text-gray500-small">사유</dt><dd>{{ reportReasonLabels[report.reason] }}</dd></div>
            <div v-if="report.detail"><dt class="text-gray500-small">자세한 내용</dt><dd class="break-words whitespace-pre-wrap">{{ report.detail }}</dd></div>
            <div><dt class="text-gray500-small">신고한 회원</dt><dd>{{ report.reporter.displayName }} (#{{ report.reporter.id }})</dd></div>
            <div><dt class="text-gray500-small">접수</dt><dd>{{ formatDateTime(report.createdAt) }}</dd></div>
          </dl>
        </section>
        <section class="card-white-base p-6" aria-labelledby="report-target-title">
          <h2 id="report-target-title" class="text-black-h3">신고 대상</h2>
          <dl class="mt-3 grid gap-2 text-gray700-psm">
            <div><dt class="text-gray500-small">종류</dt><dd>{{ reportTargetLabels[report.targetType] }} #{{ report.targetId }}</dd></div>
            <div v-if="report.company">
              <dt class="text-gray500-small">업체</dt>
              <dd class="flex flex-wrap gap-x-3">
                <RouterLink :to="`/admin/applications/${report.company.id}`" class="text-evergreen-a">{{ report.company.name }}</RouterLink>
                <RouterLink :to="{ name: 'admin-partners', query: { q: report.company.name } }" class="text-evergreen-a">이용 상태 관리</RouterLink>
              </dd>
            </div>
            <div v-if="report.targetUser">
              <dt class="text-gray500-small">{{ report.targetType === 'REVIEW' ? '리뷰 작성자' : report.targetType === 'COMPANY' ? '업체 관리 회원' : '회원' }}</dt>
              <dd>{{ report.targetUser.displayName }} (#{{ report.targetUser.id }})</dd>
            </div>
            <div v-if="report.matchId">
              <dt class="text-gray500-small">관련 매칭</dt>
              <dd><RouterLink :to="`/admin/matches/${report.matchId}`" class="text-evergreen-a">매칭 #{{ report.matchId }}</RouterLink></dd>
            </div>
          </dl>
        </section>
      </div>

      <section v-if="report.targetType === 'REVIEW'" class="card-white-base mt-4 p-6" aria-labelledby="report-review-title">
        <div class="flex flex-wrap items-center justify-between gap-3">
          <div class="flex items-center gap-3">
            <h2 id="report-review-title" class="text-black-h3">신고된 리뷰</h2>
            <UiBadge v-if="report.review" :variant="report.review.hiddenAt ? 'danger' : 'confirmed'" data-testid="review-visibility">
              {{ report.review.hiddenAt ? '숨김' : '공개 중' }}
            </UiBadge>
          </div>
          <HideReviewButton
            v-if="report.review && !report.review.hiddenAt" :lock="lock" :review-id="report.review.id"
            @hidden="refresh('리뷰를 숨겼어요. 업체 프로필과 평점에서 빠졌어요.', 'success')" @stale="refresh($event, 'warning')"
          />
        </div>
        <dl class="mt-3 grid gap-2 text-gray700-psm">
          <div>
            <dt class="text-gray500-small">신고 당시 내용</dt>
            <dd class="break-words whitespace-pre-wrap" data-testid="reported-content">{{ report.reportedContent }}</dd>
          </div>
          <template v-if="report.review">
            <div>
              <dt class="text-gray500-small">지금 리뷰 ({{ report.review.rating }}점 · {{ formatDateTime(report.review.createdAt) }} 작성)</dt>
              <dd class="break-words whitespace-pre-wrap">{{ report.review.content === report.reportedContent ? '신고 당시와 같아요.' : report.review.content }}</dd>
            </div>
            <div v-if="report.review.hiddenAt">
              <dt class="text-gray500-small">숨김 사유</dt>
              <dd class="break-words whitespace-pre-wrap">{{ report.review.hiddenReason }} · {{ formatDateTime(report.review.hiddenAt) }}</dd>
            </div>
          </template>
          <div v-else><dt class="text-gray500-small">지금 리뷰</dt><dd>작성자가 지웠어요.</dd></div>
        </dl>
      </section>

      <section class="card-white-base mt-4 p-6" aria-labelledby="report-history-title">
        <h2 id="report-history-title" class="text-black-h3">처리 이력</h2>
        <p v-if="report.history.length === 0" class="mt-3 text-gray700-psm">아직 처리하지 않았어요.</p>
        <ol v-else class="mt-3 grid gap-2" data-testid="report-history">
          <li v-for="log in report.history" :key="log.id" class="flex flex-wrap gap-2 text-gray700-psm">
            <strong class="text-black-h4">{{ auditActionLabels[log.action] }}</strong>
            <span>{{ formatDateTime(log.createdAt) }}</span>
            <span class="text-gray500-small">관리자 #{{ log.adminId }}</span>
            <span v-if="log.reason" class="w-full break-words whitespace-pre-wrap">사유: {{ log.reason }}</span>
          </li>
        </ol>
      </section>
    </template>
  </section>
</template>
