<script setup lang="ts">
import { useNotificationSync } from '@/features/sync-notifications'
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
</template>
