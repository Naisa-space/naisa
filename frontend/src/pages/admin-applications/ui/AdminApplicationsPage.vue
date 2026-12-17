<script setup lang="ts">
import { UiAlert, UiBadge, UiButton, UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { fetchApplications, type Page, type ReviewSummary } from '@/entities/admin'
import {
  approvalStatusLabels,
  formatBusinessNumber,
  formatDateTime,
  type PartnerApprovalStatus,
} from '@/entities/partner'

/** 업체 가입 신청 관리. 상태·검색어·페이지는 주소에 두어 새로고침해도 유지한다. */
const route = useRoute()
const router = useRouter()
const result = ref<Page<ReviewSummary> | null>(null)
const failed = ref(false)
const loading = ref(false)
const keyword = ref(typeof route.query.q === 'string' ? route.query.q : '')

type Filter = 'ALL' | Exclude<PartnerApprovalStatus, 'DRAFT'>
const filters: { value: Filter; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'PENDING', label: '승인 대기' },
  { value: 'REJECTED', label: '반려' },
  { value: 'APPROVED', label: '승인' },
]
const status = computed<Filter>({
  get: () => (['PENDING', 'REJECTED', 'APPROVED'].includes(String(route.query.status))
    ? (route.query.status as Filter) : 'ALL'),
  set: (value) => void navigate({ status: value === 'ALL' ? undefined : value, page: undefined }),
})
const page = computed(() => Math.max(0, Number(route.query.page) || 0))

function navigate(query: Record<string, string | undefined>) {
  return router.replace({ query: { ...route.query, ...query } })
}

async function load(): Promise<void> {
  loading.value = true
  failed.value = false
  try {
    result.value = await fetchApplications({
      status: status.value === 'ALL' ? undefined : status.value,
      q: typeof route.query.q === 'string' && route.query.q ? route.query.q : undefined,
      page: page.value,
      size: 20,
    })
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
}

watch(() => [route.query.status, route.query.q, route.query.page], load, { immediate: true })

const badge = (value: PartnerApprovalStatus) =>
  value === 'PENDING' ? 'planned' : value === 'APPROVED' ? 'confirmed' : value === 'REJECTED' ? 'danger' : 'neutral'
</script>

<template>
  <section aria-labelledby="admin-applications-title">
    <h1 id="admin-applications-title" class="text-black-h1">업체 가입 신청</h1>
    <div class="mt-6 flex flex-wrap items-end gap-3">
      <UiSegmentedControl v-model="status" label="신청 상태" :options="filters" />
      <form class="flex gap-2" role="search" @submit.prevent="navigate({ q: keyword.trim() || undefined, page: undefined })">
        <input
          v-model="keyword"
          class="input-white-base w-60"
          type="search"
          placeholder="업체명·사업자등록번호"
          aria-label="신청 검색"
          maxlength="100"
        />
        <UiButton type="submit" variant="outline">검색</UiButton>
      </form>
    </div>

    <UiAlert v-if="failed" variant="danger" class="mt-6">
      신청 목록을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!result" class="mt-6 h-64" />
    <template v-else>
      <p class="mt-6 text-gray500-small" aria-live="polite">총 {{ result.totalElements }}건</p>
      <div class="card-white-base mt-2 overflow-x-auto" :aria-busy="loading">
        <table class="w-full min-w-[40rem] text-left text-sm">
          <thead class="border-b border-gray200 text-gray500-small">
            <tr>
              <th class="px-4 py-3">업체명</th>
              <th class="px-4 py-3">사업자등록번호</th>
              <th class="px-4 py-3">대표자</th>
              <th class="px-4 py-3">상태</th>
              <th class="px-4 py-3">제출</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-gray200">
            <tr v-if="result.content.length === 0">
              <td colspan="5" class="px-4 py-10 text-center text-gray700-psm">조건에 맞는 신청이 없어요.</td>
            </tr>
            <tr v-for="item in result.content" :key="item.id" class="hover:bg-gray100">
              <td class="px-4 py-3">
                <RouterLink :to="`/admin/applications/${item.id}`" class="text-evergreen-a font-medium">{{ item.name }}</RouterLink>
              </td>
              <td class="px-4 py-3 text-gray700">{{ formatBusinessNumber(item.businessNumber) }}</td>
              <td class="px-4 py-3 text-gray700">{{ item.representativeName }}</td>
              <td class="px-4 py-3"><UiBadge :variant="badge(item.approvalStatus)">{{ approvalStatusLabels[item.approvalStatus] }}</UiBadge></td>
              <td class="px-4 py-3 text-gray500-small">{{ formatDateTime(item.submittedAt) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <nav v-if="result.totalPages > 1" class="mt-4 flex items-center justify-center gap-3" aria-label="신청 목록 페이지">
        <UiButton size="sm" variant="outline" :disabled="page === 0" @click="navigate({ page: String(page - 1) })">이전</UiButton>
        <span class="text-gray700-psm">{{ page + 1 }} / {{ result.totalPages }}</span>
        <UiButton size="sm" variant="outline" :disabled="page + 1 >= result.totalPages" @click="navigate({ page: String(page + 1) })">다음</UiButton>
      </nav>
    </template>
  </section>
</template>
