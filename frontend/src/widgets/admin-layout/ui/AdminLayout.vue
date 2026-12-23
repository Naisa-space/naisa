<script setup lang="ts">
import {
  Building2, ChartColumn, ClipboardCheck, FileText, Flag, Footprints, Handshake, Inbox, LayoutDashboard,
} from '@lucide/vue'
import { UiBadge } from '@naisa/ui'
import type { Component } from 'vue'

import { useAuthStore } from '@/entities/user'

/** 관리자 공통 레이아웃. 메뉴는 화면 이동만 하고, 권한은 서버가 요청마다 다시 확인한다. */
const auth = useAuthStore()
const links: { to: { name: string }; label: string; icon: Component }[] = [
  { to: { name: 'admin-dashboard' }, label: '대시보드', icon: LayoutDashboard },
  { to: { name: 'admin-applications' }, label: '가입 신청', icon: ClipboardCheck },
  { to: { name: 'admin-partners' }, label: '등록 업체', icon: Building2 },
  { to: { name: 'admin-quotes' }, label: '견적 현황', icon: FileText },
  { to: { name: 'admin-matches' }, label: '매칭 현황', icon: Handshake },
  { to: { name: 'admin-reports' }, label: '신고 관리', icon: Flag },
  { to: { name: 'admin-inquiries' }, label: '문의 관리', icon: Inbox },
  { to: { name: 'admin-stats' }, label: '운영 통계', icon: ChartColumn },
  { to: { name: 'admin-visits' }, label: '방문자 통계', icon: Footprints },
]
</script>

<template>
  <div class="grid grid-cols-1 gap-6 lg:grid-cols-[14rem_minmax(0,1fr)]">
    <aside class="grid min-w-0 grid-cols-1 content-start gap-4">
      <div class="card-white-base p-4">
        <UiBadge variant="danger">관리자</UiBadge>
        <p class="mt-2 truncate text-black-h4">{{ auth.user?.displayName }}</p>
        <p class="text-gray500-small">운영 관리 화면</p>
      </div>
      <nav aria-label="관리자 메뉴" class="flex gap-1 overflow-x-auto lg:flex-col">
        <RouterLink
          v-for="link in links"
          :key="link.label"
          :to="link.to"
          class="flex items-center gap-2 rounded-input px-3 py-2 text-sm font-medium whitespace-nowrap text-gray700"
          exact-active-class="bg-green50 font-bold text-evergreen"
        >
          <component :is="link.icon" class="size-4" aria-hidden="true" />
          {{ link.label }}
        </RouterLink>
      </nav>
    </aside>
    <div class="min-w-0"><slot /></div>
  </div>
</template>
