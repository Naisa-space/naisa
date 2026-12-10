<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'

import { UiAlert, UiButton } from '@naisa/ui'

import { useAuthStore } from '@/entities/user'
import { consumeLoginReturnPath } from '@/features/kakao-login'

const router = useRouter()
const auth = useAuthStore()
const failed = ref(false)

async function confirmLogin(): Promise<void> {
  failed.value = false
  const status = await auth.checkAuth(true)
  if (status === 'authenticated') {
    const next = consumeLoginReturnPath()
    await router.replace(auth.user?.signupCompleted
      ? next : { name: 'signup-complete', query: { next } })
  } else if (status === 'anonymous') {
    await router.replace({ name: 'login', query: { error: 'oauth_failed' } })
  } else {
    failed.value = true
  }
}

onMounted(() => { void confirmLogin() })
</script>

<template>
  <section class="card-white-base mx-auto max-w-xl p-8 text-center" aria-live="polite">
    <template v-if="failed">
      <h1 class="text-black-h1">로그인 상태를 확인하지 못했어요</h1>
      <UiAlert variant="danger" class="mt-4">연결을 확인한 뒤 다시 시도해 주세요.</UiAlert>
      <UiButton class="mt-6" @click="confirmLogin">다시 확인</UiButton>
    </template>
    <template v-else>
      <h1 class="text-black-h1">로그인을 확인하고 있어요</h1>
      <p class="text-gray700-sub mt-3">잠시만 기다려 주세요.</p>
    </template>
  </section>
</template>
