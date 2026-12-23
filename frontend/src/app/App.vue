<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'

import { useAuthStore } from '@/entities/user'
import { useNotificationSync } from '@/features/sync-notifications'
import { trackVisit } from '@/features/track-visit'
import { ConfirmHost, LoginPromptHost } from '@/shared/ui'
import { AppHeader } from '@/widgets/app-header'
import { isOnboardingRoute, OnboardingLayout } from '@/widgets/onboarding-layout'
import { ChatLauncher } from '@/widgets/workspace-panel'

useNotificationSync()
const route = useRoute()
const auth = useAuthStore()
const onboarding = computed(() => isOnboardingRoute(route))
// 방문자 통계(#177). 로그인 확인이 끝난 뒤 하루 한 번 알린다. 화면에는 보이지 않는다.
watch(
  () => [auth.status, auth.user?.id] as const,
  ([status, userId]) => {
    if (status === 'authenticated' && userId != null) void trackVisit(`user:${userId}`)
    else if (status === 'anonymous') void trackVisit('anon')
  },
  { immediate: true },
)
/** 로그인한 사용자 화면에서 떠 있는 챗봇을 띄운다. 워크스페이스는 자기 프로젝트로 따로 띄우고, 업체·관리자 화면은 뺀다. */
const showChat = computed(
  () =>
    auth.status === 'authenticated' &&
    !route.meta.layout &&
    !onboarding.value &&
    !route.path.startsWith('/partner') &&
    !route.path.startsWith('/admin'),
)
</script>

<template>
  <!-- 워크스페이스는 자체 헤더와 전체 화면 레이아웃을 쓴다. -->
  <RouterView v-if="$route.meta.layout === 'workspace' || $route.meta.layout === 'shared'" />
  <!-- 가입 직후 MIBT 온보딩은 헤더 없이 화면 전체를 쓴다. 마치거나 건너뛰면 일반 화면으로 돌아간다. -->
  <OnboardingLayout v-else-if="onboarding">
    <RouterView />
  </OnboardingLayout>
  <template v-else>
    <AppHeader />
    <main class="mx-auto max-w-content px-4 py-12 max-sm:py-8">
      <RouterView />
    </main>
  </template>
  <!-- 브라우저 기본 확인창 대신 쓰는 앱 확인창. 모든 화면이 함께 쓴다. -->
  <ConfirmHost />
  <!-- 로그인이 필요한 화면에 들어가려 할 때 띄우는 안내. -->
  <LoginPromptHost />
  <ChatLauncher v-if="showChat" />
</template>
