<script setup lang="ts">
import { Building2, CalendarCheck, ClipboardList, FileText, Handshake, History, LayoutDashboard, MapPinned, Star } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSkeleton } from '@naisa/ui'
import { onMounted } from 'vue'

import { businessStatusLabels, serviceStatusLabels, usePartnerProfileStore } from '@/entities/partner'

/** 승인된 업체 회원 공통 레이아웃. 업체 정보를 한 번 불러와 하위 화면이 함께 쓴다. */
const store = usePartnerProfileStore()
onMounted(() => void store.load())

const links = [
  { to: { name: 'partner-home' }, label: '대시보드', icon: LayoutDashboard },
  { to: '/partner/console/requests', label: '신규 견적 요청', icon: ClipboardList },
  { to: '/partner/console/offers', label: '견적 관리', icon: FileText },
  { to: '/partner/console/matches', label: '받은 매칭 요청', icon: Handshake },
  { to: '/partner/console/moves', label: '이사 일정', icon: CalendarCheck },
  { to: '/partner/console/history', label: '매칭 이력', icon: History },
  { to: '/partner/console/reviews', label: '리뷰 관리', icon: Star },
  { to: { name: 'partner-profile' }, label: '업체 프로필', icon: Building2 },
  { to: { name: 'partner-settings' }, label: '서비스 설정', icon: MapPinned },
]
</script>

<template>
  <div class="grid gap-6 lg:grid-cols-[14rem_minmax(0,1fr)]">
    <aside class="grid content-start gap-4">
      <div class="card-white-base p-4">
        <p class="text-gray500-small">이사업체</p>
        <UiSkeleton v-if="!store.profile" class="mt-2 h-6" />
        <template v-else>
          <p class="mt-1 truncate text-black-h4">{{ store.profile.name }}</p>
          <div class="mt-2 flex flex-wrap gap-1">
            <UiBadge :variant="store.profile.businessStatus === 'OPEN' ? 'confirmed' : 'neutral'">
              {{ businessStatusLabels[store.profile.businessStatus] }}
            </UiBadge>
            <UiBadge v-if="store.profile.serviceStatus === 'SUSPENDED'" variant="danger">
              {{ serviceStatusLabels.SUSPENDED }}
            </UiBadge>
          </div>
        </template>
      </div>
      <nav aria-label="업체 메뉴" class="flex gap-1 overflow-x-auto lg:flex-col">
        <RouterLink
          v-for="link in links"
          :key="link.label"
          :to="link.to"
          class="flex items-center gap-2 rounded-input px-3 py-2 text-sm font-medium whitespace-nowrap text-gray700 hover:bg-gray100"
          exact-active-class="bg-green50 font-bold text-evergreen"
        >
          <component :is="link.icon" class="size-4" aria-hidden="true" />
          {{ link.label }}
        </RouterLink>
      </nav>
    </aside>

    <div class="min-w-0">
      <UiAlert v-if="store.status === 'error' && !store.profile" variant="danger">
        업체 정보를 불러오지 못했어요.
        <template #action><UiButton size="sm" variant="dangerline" @click="store.load()">다시 시도</UiButton></template>
      </UiAlert>
      <template v-else>
        <UiAlert v-if="store.profile?.serviceStatus === 'SUSPENDED'" variant="warning" class="mb-4">
          서비스 이용이 정지되어 정보를 바꿀 수 없어요. 사유: {{ store.profile.serviceStatusReason }}
        </UiAlert>
        <slot />
      </template>
    </div>
  </div>
</template>
