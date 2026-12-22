<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'

import { UiAlert, UiButton, UiIconNav } from '@naisa/ui'
import homeIcon from '@naisa/ui/assets/nav-home.webp'
import mypageIcon from '@naisa/ui/assets/nav-mypage.webp'
import notificationsIcon from '@naisa/ui/assets/nav-notifications.webp'
import workspacesIcon from '@naisa/ui/assets/nav-workspaces.webp'

import { useNotificationStore } from '@/entities/notification'
import { useAuthStore } from '@/entities/user'
import { logout } from '@/features/logout'
import { ApiClientError } from '@/shared/api'
import { BrandLogo } from '@/shared/ui'

const auth = useAuthStore()
const router = useRouter()
const loggingOut = ref(false)
const logoutError = ref('')
const notifications = useNotificationStore()
const unread = computed(() => notifications.unreadCount)
const accountPath = computed(() => auth.status === 'authenticated'
  ? '/signup/complete' : '/login')
const accountLabel = computed(() => auth.status === 'authenticated'
  ? '가입 마무리' : '로그인')

const links = [
  { to: '/', label: 'home', icon: homeIcon },
  { to: '/work-spaces', label: 'work-spaces', icon: workspacesIcon },
  { to: '/mypage', label: 'mypage', icon: mypageIcon },
]

async function signOut(): Promise<void> {
  if (loggingOut.value) return
  loggingOut.value = true
  logoutError.value = ''
  try {
    await logout()
  } catch (error) {
    if (!(error instanceof ApiClientError && error.status === 401)) {
      logoutError.value = '로그아웃하지 못했어요. 잠시 후 다시 시도해 주세요.'
      return
    }
  } finally {
    loggingOut.value = false
  }
  auth.clearAuth()
  await router.replace('/')
}
</script>

<template>
  <header class="relative z-20 border-b border-gray200 bg-white">
    <div class="mx-auto flex min-h-header max-w-[1440px] flex-wrap items-center justify-between gap-2 px-4 py-2 sm:px-8 lg:px-12">
      <RouterLink to="/" class="rounded-button"><BrandLogo /></RouterLink>
      <nav class="flex flex-wrap items-center justify-end gap-1 sm:gap-3" aria-label="주요 메뉴">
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
          class="group relative rounded-card"
        >
          <!-- 다른 메뉴처럼 3D 아이콘을 쓴다. -->
          <UiIconNav :src="notificationsIcon" label="알림" :active="$route.path === '/notifications'" />
          <span
            v-if="unread"
            data-testid="unread-count"
            class="absolute top-0.5 right-0.5 min-w-4 rounded-full bg-red600 px-1 text-center text-[0.625rem] leading-4 font-bold text-white"
            aria-hidden="true"
          >{{ unread > 99 ? '99+' : unread }}</span>
        </RouterLink>
        <RouterLink v-if="auth.user?.role === 'ADMIN'" to="/admin" class="btn btn-sm btn-red600-dangerline max-sm:px-2">관리자</RouterLink>
        <RouterLink
          v-if="auth.status !== 'authenticated' || !auth.user?.signupCompleted"
          :to="accountPath"
          class="btn btn-sm btn-gray700-ghost"
        >{{ accountLabel }}</RouterLink>
        <UiButton
          v-if="auth.status === 'authenticated'"
          variant="ghost"
          size="sm"
          :loading="loggingOut"
          loading-text="로그아웃 중…"
          @click="signOut"
        >로그아웃</UiButton>
      </nav>
    </div>
    <div v-if="logoutError" class="mx-auto max-w-[1440px] px-4 sm:px-8 lg:px-12 pb-3">
      <UiAlert variant="danger">{{ logoutError }}</UiAlert>
    </div>
  </header>
</template>
