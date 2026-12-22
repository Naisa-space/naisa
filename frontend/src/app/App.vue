<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

import { useAuthStore } from '@/entities/user'
import { useNotificationSync } from '@/features/sync-notifications'
import { ConfirmHost } from '@/shared/ui'
import { AppHeader } from '@/widgets/app-header'
import { ChatLauncher } from '@/widgets/workspace-panel'

useNotificationSync()
const route = useRoute()
const auth = useAuthStore()
/** 로그인한 사용자 화면에서 떠 있는 챗봇을 띄운다. 워크스페이스는 자기 프로젝트로 따로 띄우고, 업체·관리자 화면은 뺀다. */
const showChat = computed(
  () =>
    auth.status === 'authenticated' &&
    !route.meta.layout &&
    !route.path.startsWith('/partner') &&
    !route.path.startsWith('/admin'),
)
</script>

<template>
  <!-- 워크스페이스는 자체 헤더와 전체 화면 레이아웃을 쓴다. -->
  <RouterView v-if="$route.meta.layout === 'workspace' || $route.meta.layout === 'shared'" />
  <template v-else>
    <AppHeader />
    <main class="mx-auto max-w-content px-4 py-12 max-sm:py-8">
      <RouterView />
    </main>
  </template>
  <!-- 브라우저 기본 확인창 대신 쓰는 앱 확인창. 모든 화면이 함께 쓴다. -->
  <ConfirmHost />
  <ChatLauncher v-if="showChat" />
</template>
