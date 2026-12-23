<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import loginCharacters from '@naisa/ui/assets/login-characters.webp'

import { SignupForm, trySignup, type SignupResult } from '@/features/local-account'

import { useAuthStore } from '@/entities/user'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const next = computed(() => {
  const value = route.query.next
  return typeof value === 'string' && value.startsWith('/') && !value.startsWith('//') ? value : undefined
})

async function submit(loginId: string, password: string): Promise<SignupResult> {
  const result = await trySignup(loginId, password)
  if (result !== 'ok') return result
  auth.clearAuth()
  if (await auth.checkAuth(true) !== 'authenticated') return 'failed'
  // 새 회원은 MIBT 온보딩이 남아 있어 라우터 가드가 온보딩으로 먼저 보낸다.
  await router.replace(next.value ?? '/work-spaces')
  return 'ok'
}
</script>

<template>
  <section
    aria-labelledby="signup-title"
    class="card-white-base mx-auto grid max-w-4xl items-center overflow-hidden md:grid-cols-[11fr_9fr]"
  >
    <img
      :src="loginCharacters"
      alt="초록 담요 위에 나란히 앉은 노란 상자와 주황 상자 캐릭터"
      width="1000"
      height="638"
      class="h-auto w-full object-contain p-4"
    />
    <div class="p-8 md:py-16 md:pr-12">
      <h1 id="signup-title" class="text-black-h1">회원가입</h1>
      <p class="mt-2 text-gray700-sub">아이디와 비밀번호만 정하면 바로 시작할 수 있어요.</p>
      <SignupForm class="mt-8" :submit="submit" />
      <p class="mt-6 text-center text-gray500-small">
        이미 계정이 있나요?
        <RouterLink :to="{ name: 'login', query: next ? { next } : {} }" class="text-evergreen-a">로그인</RouterLink>
      </p>
    </div>
  </section>
</template>
