<script setup lang="ts">
import { onMounted } from 'vue'
import { useRoute } from 'vue-router'

import { useAuthStore } from '@/entities/user'
import { AppHeader } from '@/widgets/app-header'

const auth = useAuthStore()
const route = useRoute()
onMounted(() => {
  if (!route.meta.anonymous) void auth.checkAuth()
})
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
