<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'

import { UiAlert, UiButton } from '@naisa/ui'

import { useAuthStore } from '@/entities/user'
import { logout } from '@/features/logout'
import { ApiClientError } from '@/shared/api'
import { BrandLogo } from '@/shared/ui'

const auth = useAuthStore()
const router = useRouter()
const loggingOut = ref(false)
const logoutError = ref('')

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
  <!-- 온보딩을 마치기 전에는 다른 화면으로 가는 헤더·챗봇 없이 화면 전체를 덮는다. -->
  <div class="onboarding-backdrop relative min-h-dvh overflow-x-hidden">
    <div class="mx-auto flex max-w-[1440px] items-center justify-between gap-2 px-4 py-4 sm:px-8 lg:px-12">
      <BrandLogo />
      <UiButton variant="ghost" size="sm" :loading="loggingOut" loading-text="로그아웃 중…" @click="signOut">로그아웃</UiButton>
    </div>
    <UiAlert v-if="logoutError" variant="danger" class="mx-auto mb-4 max-w-content">{{ logoutError }}</UiAlert>
    <main class="mx-auto max-w-content px-4 pb-16 pt-4 max-sm:pt-2">
      <slot />
    </main>
  </div>
</template>

<style scoped>
.onboarding-backdrop {
  background:
    radial-gradient(60rem 30rem at 10% -10%, color-mix(in srgb, var(--color-greenlily) 55%, transparent), transparent 70%),
    radial-gradient(50rem 28rem at 100% 0%, color-mix(in srgb, var(--color-wall-sand) 70%, transparent), transparent 70%),
    var(--color-wall-ivory);
}
</style>
