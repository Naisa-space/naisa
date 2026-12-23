<script setup lang="ts">
import { UiAlert, UiBadge, UiButton, UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import { computed, reactive, ref } from 'vue'

import {
  type AdminInquiry,
  AdminFailureAlert,
  AdminPager,
  changeInquiryStatus,
  fetchAdminInquiries,
  INQUIRY_MEMO_MAX,
  inquiryCategoryLabels,
  inquiryStatusBadges,
  inquiryStatusLabels,
  InquiryPhotos,
  type InquiryStatus,
  pickOption,
  useAdminLoad,
  useAdminQuery,
} from '@/entities/admin'
import { formatDateTime } from '@/entities/partner'

/** 사용자가 보낸 문의·피드백. 줄을 펼쳐 내용을 보고 처리 완료로 표시한다. */
const { text, page, filter, goPage } = useAdminQuery()

const statuses = Object.keys(inquiryStatusLabels) as InquiryStatus[]
const statusOptions: { value: 'ALL' | InquiryStatus; label: string }[] =
  [{ value: 'ALL', label: '전체' }, ...statuses.map((value) => ({ value, label: inquiryStatusLabels[value] }))]
const status = computed({
  get: () => pickOption(text('status'), statuses) ?? 'ALL',
  set: (value) => void filter({ status: value === 'ALL' ? undefined : value }),
})

const { data: result, failure, loading, load } = useAdminLoad(
  () => ({ status: status.value === 'ALL' ? undefined : status.value, page: page.value, size: 20 }),
  fetchAdminInquiries,
)

const memos = reactive<Record<number, string>>({})
const saving = ref<number | null>(null)
const saveFailed = ref<number | null>(null)
const opened = reactive(new Set<number>())

const memoOf = (row: AdminInquiry) => memos[row.id] ?? row.adminMemo ?? ''

async function change(row: AdminInquiry, next: InquiryStatus): Promise<void> {
  saving.value = row.id
  saveFailed.value = null
  try {
    const updated = await changeInquiryStatus(row.id, next, memoOf(row))
    Object.assign(row, updated)
    delete memos[row.id]
  } catch {
    saveFailed.value = row.id
  } finally {
    saving.value = null
  }
}
</script>

<template>
  <section aria-labelledby="admin-inquiries-title">
    <h1 id="admin-inquiries-title" class="text-black-h1">문의 관리</h1>
    <p class="mt-2 text-gray700-psm">메인의 '문의하기'로 들어온 질문·오류 제보·기능 제안이에요. 줄을 누르면 내용을 볼 수 있어요.</p>
    <div class="mt-6">
      <UiSegmentedControl v-model="status" label="처리 상태" :options="statusOptions" />
    </div>

    <AdminFailureAlert v-if="failure" class="mt-6" :failure="failure" subject="문의 목록" @retry="load" />
    <UiSkeleton v-else-if="!result" class="mt-6 h-64" role="status" aria-label="문의 목록을 불러오는 중" />
    <template v-else>
      <p class="mt-6 text-gray500-small" aria-live="polite" data-testid="total">총 {{ result.totalElements }}건</p>
      <div class="mt-2 grid gap-2" :aria-busy="loading">
        <p v-if="result.content.length === 0" class="card-white-base px-4 py-10 text-center text-gray700-psm">
          조건에 맞는 문의가 없어요.
        </p>
        <details
          v-for="row in result.content"
          :key="row.id"
          class="card-white-base group"
          :data-testid="`inquiry-${row.id}`"
          @toggle="($event.target as HTMLDetailsElement).open ? opened.add(row.id) : opened.delete(row.id)"
        >
          <summary class="flex cursor-pointer flex-wrap items-center gap-x-3 gap-y-1 px-4 py-3 [&::-webkit-details-marker]:hidden">
            <UiBadge :variant="inquiryStatusBadges[row.status]">{{ inquiryStatusLabels[row.status] }}</UiBadge>
            <span class="text-gray500-small">{{ inquiryCategoryLabels[row.category] }}</span>
            <span class="min-w-0 flex-1 truncate font-semibold text-black">{{ row.title }}</span>
            <span class="text-gray500-small">{{ row.userName ?? '비회원' }}</span>
            <span class="text-gray500-small">{{ formatDateTime(row.createdAt) }}</span>
          </summary>
          <div class="grid gap-4 border-t border-gray200 px-4 py-4">
            <p class="text-sm whitespace-pre-wrap text-gray700">{{ row.content }}</p>
            <InquiryPhotos v-if="opened.has(row.id) && row.photoCount" :inquiry-id="row.id" />
            <p v-else-if="!row.photoCount" class="text-gray500-small">첨부 사진이 없어요.</p>
            <RouterLink v-if="row.workspaceAvailable"
              :to="{ name: 'admin-inquiry-workspace', params: { inquiryId: row.id } }"
              class="btn btn-md btn-evergreen-primary justify-self-start">워크스페이스 보기</RouterLink>
            <p v-else class="text-gray500-small">{{ row.workspaceId ? '연결한 워크스페이스가 삭제되었어요.' : '연결한 워크스페이스가 없어요.' }}</p>
            <dl class="grid grid-cols-[auto_1fr] gap-x-4 gap-y-1 text-sm">
              <dt class="text-gray500">문의 번호</dt><dd>#{{ row.id }}</dd>
              <dt class="text-gray500">보낸 사람</dt><dd>{{ row.userName ? `${row.userName} (회원 #${row.userId})` : '비회원' }}</dd>
              <dt class="text-gray500">답변 이메일</dt>
              <dd>
                <a v-if="row.email" :href="`mailto:${row.email}`" class="text-evergreen-a">{{ row.email }}</a>
                <span v-else class="text-gray500">남기지 않음</span>
              </dd>
              <template v-if="row.handledAt">
                <dt class="text-gray500">처리한 때</dt><dd>{{ formatDateTime(row.handledAt) }}</dd>
              </template>
            </dl>
            <div class="grid gap-1">
              <label :for="`memo-${row.id}`" class="text-gray700-label">관리자 메모</label>
              <textarea
                :id="`memo-${row.id}`"
                :value="memoOf(row)"
                class="input-white-base min-h-20"
                :maxlength="INQUIRY_MEMO_MAX"
                placeholder="답변한 내용이나 처리 결과를 적어 두세요. 관리자만 봐요."
                @input="memos[row.id] = ($event.target as HTMLTextAreaElement).value"
              />
            </div>
            <UiAlert v-if="saveFailed === row.id" variant="danger">저장하지 못했어요. 잠시 후 다시 시도해 주세요.</UiAlert>
            <div class="flex flex-wrap gap-2">
              <UiButton
                v-if="row.status === 'RECEIVED'"
                size="sm"
                :loading="saving === row.id"
                loading-text="저장하는 중…"
                @click="change(row, 'RESOLVED')"
              >
                처리 완료로 표시
              </UiButton>
              <template v-else>
                <UiButton size="sm" variant="outline" :loading="saving === row.id" loading-text="저장하는 중…" @click="change(row, 'RESOLVED')">
                  메모 저장
                </UiButton>
                <UiButton size="sm" variant="ghost" :disabled="saving === row.id" @click="change(row, 'RECEIVED')">
                  다시 확인 전으로
                </UiButton>
              </template>
            </div>
          </div>
        </details>
      </div>
      <AdminPager :page="page" :total-pages="result.totalPages" label="문의 목록" @go="goPage" />
    </template>
  </section>
</template>
