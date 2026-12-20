<script setup lang="ts">
import { Bell } from '@lucide/vue'
import { computed } from 'vue'

import { UiIconNav } from '@naisa/ui'
import homeIcon from '@naisa/ui/assets/nav-home.webp'
import mypageIcon from '@naisa/ui/assets/nav-mypage.webp'
import workspacesIcon from '@naisa/ui/assets/nav-workspaces.webp'

import { useNotificationStore } from '@/entities/notification'
import { useAuthStore } from '@/entities/user'
import { BrandLogo } from '@/shared/ui'

const auth = useAuthStore()
const notifications = useNotificationStore()
const unread = computed(() => notifications.unreadCount)
const accountPath = computed(() => auth.status === 'authenticated'
  ? auth.user?.signupCompleted ? '/mypage' : '/signup/complete' : '/login')
const accountLabel = computed(() => auth.status === 'authenticated'
  ? auth.user?.signupCompleted ? '내 정보' : '가입 마무리' : '로그인')

const links = [
  { to: '/', label: 'home', icon: homeIcon },
  { to: '/work-spaces', label: 'work-spaces', icon: workspacesIcon },
  { to: '/mypage', label: 'mypage', icon: mypageIcon },
]
</script>

<template>
  <header class="relative z-20 border-b border-gray200 bg-white">
    <div class="mx-auto flex h-header max-w-content items-center justify-between gap-2 px-4">
      <RouterLink to="/" class="rounded-button"><BrandLogo /></RouterLink>
      <nav class="flex items-center gap-1 sm:gap-3" aria-label="주요 메뉴">
        <RouterLink
          v-for="link in links"
          :key="link.to"
          :to="link.to"
          :aria-label="link.label"
          class="group rounded-card"
        >
          <UiIconNav :src="link.icon" :label="link.label" :active="$route.path === link.to" />
        </RouterLink>
        <RouterLink
          v-if="auth.user?.signupCompleted"
          to="/notifications"
          :aria-label="unread ? `알림, 읽지 않음 ${unread}개` : '알림'"
          class="relative flex size-9 items-center justify-center rounded-button text-gray700 hover:bg-gray100"
          active-class="text-evergreen"
        >
          <Bell class="size-5" aria-hidden="true" />
          <span
            v-if="unread"
            data-testid="unread-count"
            class="absolute -top-0.5 -right-0.5 min-w-4 rounded-full bg-red600 px-1 text-center text-[0.625rem] leading-4 font-bold text-white"
            aria-hidden="true"
          >{{ unread > 99 ? '99+' : unread }}</span>
        </RouterLink>
        <RouterLink v-if="auth.user?.role === 'ADMIN'" to="/admin" class="btn btn-sm btn-red600-dangerline max-sm:px-2">관리자</RouterLink>
        <!-- 좁은 화면에서는 같은 곳으로 가는 mypage 아이콘만 남겨 가로로 넘치지 않게 한다. -->
        <RouterLink
          :to="accountPath"
          class="btn btn-sm btn-gray700-ghost"
          :class="{ 'max-sm:hidden': accountPath === '/mypage' }"
        >{{ accountLabel }}</RouterLink>
      </nav>
    </div>
  </header>
</template>
