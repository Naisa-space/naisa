<script setup lang="ts">
import { useNotificationSync } from '@/features/sync-notifications'
import { ConfirmHost } from '@/shared/ui'
import { AppHeader } from '@/widgets/app-header'

useNotificationSync()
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
</template>
