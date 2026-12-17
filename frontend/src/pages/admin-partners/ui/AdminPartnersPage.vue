<script setup lang="ts">
import { UiAlert, UiBadge, UiButton, UiSegmentedControl, UiSkeleton } from '@naisa/ui'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { fetchPartners, type Page, type PartnerSummary } from '@/entities/admin'
import {
  businessStatusLabels,
  formatBusinessNumber,
  formatDateTime,
  type PartnerServiceStatus,
  serviceStatusLabels,
} from '@/entities/partner'
import { ServiceStatusAction } from '@/features/manage-partner-service'

/** 등록(승인) 업체 관리. 이용 상태와 영업 상태를 함께 보고 정지·해제한다. */
const route = useRoute()
const router = useRouter()
const result = ref<Page<PartnerSummary> | null>(null)
const failed = ref(false)
const notice = ref('')
const keyword = ref(typeof route.query.q === 'string' ? route.query.q : '')

type Filter = 'ALL' | PartnerServiceStatus
const filters: { value: Filter; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'ACTIVE', label: '이용 중' },
  { value: 'SUSPENDED', label: '이용 정지' },
]
const status = computed<Filter>({
  get: () => (route.query.serviceStatus === 'ACTIVE' || route.query.serviceStatus === 'SUSPENDED'
    ? route.query.serviceStatus : 'ALL'),
  set: (value) => void navigate({ serviceStatus: value === 'ALL' ? undefined : value, page: undefined }),
})
const page = computed(() => Math.max(0, Number(route.query.page) || 0))

function navigate(query: Record<string, string | undefined>) {
  return router.replace({ query: { ...route.query, ...query } })
}

async function load(): Promise<void> {
  failed.value = false
  try {
    result.value = await fetchPartners({
      serviceStatus: status.value === 'ALL' ? undefined : status.value,
      q: typeof route.query.q === 'string' && route.query.q ? route.query.q : undefined,
      page: page.value,
      size: 20,
    })
  } catch {
    failed.value = true
  }
}
watch(() => [route.query.serviceStatus, route.query.q, route.query.page], load, { immediate: true })

function changed(message: string): void {
  notice.value = message
  void load()
}
</script>

<template>
  <section aria-labelledby="admin-partners-title">
    <h1 id="admin-partners-title" class="text-black-h1">등록 업체 관리</h1>
    <div class="mt-6 flex flex-wrap items-end gap-3">
      <UiSegmentedControl v-model="status" label="이용 상태" :options="filters" />
      <form class="flex gap-2" role="search" @submit.prevent="navigate({ q: keyword.trim() || undefined, page: undefined })">
        <input v-model="keyword" class="input-white-base w-60" type="search" placeholder="업체명·사업자등록번호"
          aria-label="업체 검색" maxlength="100" />
        <UiButton type="submit" variant="outline">검색</UiButton>
      </form>
    </div>
    <UiAlert v-if="notice" variant="success" class="mt-4">{{ notice }}</UiAlert>

    <UiAlert v-if="failed" variant="danger" class="mt-6">
      업체 목록을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <UiSkeleton v-else-if="!result" class="mt-6 h-64" />
    <template v-else>
      <p class="mt-6 text-gray500-small">총 {{ result.totalElements }}곳</p>
      <div class="card-white-base mt-2 overflow-x-auto">
        <table class="w-full min-w-[44rem] text-left text-sm">
          <thead class="border-b border-gray200 text-gray500-small">
            <tr>
              <th class="px-4 py-3">업체명</th>
              <th class="px-4 py-3">사업자등록번호</th>
              <th class="px-4 py-3">영업</th>
              <th class="px-4 py-3">이용 상태</th>
              <th class="px-4 py-3">승인</th>
              <th class="px-4 py-3"><span class="sr-only">작업</span></th>
            </tr>
          </thead>
          <tbody class="divide-y divide-gray200">
            <tr v-if="result.content.length === 0">
              <td colspan="6" class="px-4 py-10 text-center text-gray700-psm">조건에 맞는 업체가 없어요.</td>
            </tr>
            <tr v-for="partner in result.content" :key="partner.id">
              <td class="px-4 py-3 font-medium text-black">
                <RouterLink :to="`/admin/applications/${partner.id}`" class="text-evergreen-a">{{ partner.name }}</RouterLink>
              </td>
              <td class="px-4 py-3 text-gray700">{{ formatBusinessNumber(partner.businessNumber) }}</td>
              <td class="px-4 py-3"><UiBadge variant="neutral">{{ businessStatusLabels[partner.businessStatus] }}</UiBadge></td>
              <td class="px-4 py-3">
                <UiBadge :variant="partner.serviceStatus === 'ACTIVE' ? 'confirmed' : 'danger'">
                  {{ serviceStatusLabels[partner.serviceStatus] }}
                </UiBadge>
                <p v-if="partner.serviceStatusReason && partner.serviceStatus === 'SUSPENDED'" class="mt-1 text-gray500-small">
                  {{ partner.serviceStatusReason }}
                </p>
              </td>
              <td class="px-4 py-3 text-gray500-small">{{ formatDateTime(partner.approvedAt) }}</td>
              <td class="px-4 py-3 text-right"><ServiceStatusAction :partner="partner" @changed="changed" /></td>
            </tr>
          </tbody>
        </table>
      </div>
      <nav v-if="result.totalPages > 1" class="mt-4 flex items-center justify-center gap-3" aria-label="업체 목록 페이지">
        <UiButton size="sm" variant="outline" :disabled="page === 0" @click="navigate({ page: String(page - 1) })">이전</UiButton>
        <span class="text-gray700-psm">{{ page + 1 }} / {{ result.totalPages }}</span>
        <UiButton size="sm" variant="outline" :disabled="page + 1 >= result.totalPages" @click="navigate({ page: String(page + 1) })">다음</UiButton>
      </nav>
    </template>
  </section>
</template>
