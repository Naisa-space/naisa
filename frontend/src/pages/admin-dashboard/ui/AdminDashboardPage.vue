<script setup lang="ts">
import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import { onMounted, ref } from 'vue'

import {
  type AdminDashboard,
  type AuditLog,
  auditActionLabels,
  auditTargetLabels,
  fetchAdminDashboard,
  fetchAuditLogs,
} from '@/entities/admin'
import { formatDateTime } from '@/entities/partner'

/** 승인 대기와 업체 관리로 바로 가는 관리자 첫 화면 */
const dashboard = ref<AdminDashboard | null>(null)
const recent = ref<AuditLog[]>([])
const failed = ref(false)

async function load(): Promise<void> {
  failed.value = false
  try {
    const [counts, logs] = await Promise.all([fetchAdminDashboard(), fetchAuditLogs({ size: 5 })])
    dashboard.value = counts
    recent.value = logs.content
  } catch {
    failed.value = true
  }
}
onMounted(load)

const cards = [
  { key: 'pendingApplications', label: '승인 대기 신청', to: '/admin/applications?status=PENDING', tone: 'text-orange700-warning' },
  { key: 'rejectedApplications', label: '반려된 신청', to: '/admin/applications?status=REJECTED', tone: 'text-gray700' },
  { key: 'activePartners', label: '이용 중 업체', to: '/admin/partners?serviceStatus=ACTIVE', tone: 'text-evergreen' },
  { key: 'suspendedPartners', label: '이용 정지 업체', to: '/admin/partners?serviceStatus=SUSPENDED', tone: 'text-red600-error' },
] as const
</script>

<template>
  <section aria-labelledby="admin-dashboard-title">
    <h1 id="admin-dashboard-title" class="text-black-h1">관리자 대시보드</h1>
    <UiAlert v-if="failed" variant="danger" class="mt-6">
      집계를 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <div v-else-if="!dashboard" class="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4" role="status" aria-label="집계를 불러오는 중">
      <UiSkeleton v-for="index in 4" :key="index" class="h-28" />
    </div>
    <template v-else>
      <ul class="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <li v-for="card in cards" :key="card.key">
          <RouterLink :to="card.to" class="card-white-base block p-5 hover:border-evergreen" :data-testid="card.key">
            <p class="text-gray700-label">{{ card.label }}</p>
            <p class="mt-2 text-black-h1" :class="card.tone">{{ dashboard[card.key] }}</p>
          </RouterLink>
        </li>
      </ul>

      <section class="card-white-base mt-6 p-6" aria-labelledby="recent-audit-title">
        <h2 id="recent-audit-title" class="text-black-h3">최근 관리 기록</h2>
        <p v-if="recent.length === 0" class="mt-3 text-gray700-psm">아직 처리한 작업이 없어요.</p>
        <ul v-else class="mt-3 divide-y divide-gray200">
          <li v-for="log in recent" :key="log.id" class="flex flex-wrap items-center justify-between gap-2 py-2">
            <span class="text-black-psm">
              {{ auditActionLabels[log.action] }} · {{ auditTargetLabels[log.targetType] }} #{{ log.targetId }}
              <span v-if="log.reason" class="text-gray500-small">— {{ log.reason }}</span>
            </span>
            <span class="text-gray500-small">{{ formatDateTime(log.createdAt) }}</span>
          </li>
        </ul>
      </section>
    </template>
  </section>
</template>
