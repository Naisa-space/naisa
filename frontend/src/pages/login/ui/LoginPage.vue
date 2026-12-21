<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { UiAlert, UiButton, UiTextField } from '@naisa/ui'
import loginCharacters from '@naisa/ui/assets/login-characters.webp'

import { startKakaoLogin } from '@/features/kakao-login'

import { useAuthStore } from '@/entities/user'
import { isDemoLoginAvailable, loginDemo } from '@/features/demo-login'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const demoAvailable = ref(false)
const loginId = ref('')
const password = ref('')
const submitting = ref(false)
const demoError = ref('')
onMounted(async () => { demoAvailable.value = await isDemoLoginAvailable() })

async function submitDemo(): Promise<void> {
  if (submitting.value) return
  submitting.value = true
  demoError.value = ''
  try {
    await loginDemo(loginId.value, password.value)
    password.value = ''
    auth.clearAuth()
    if (await auth.checkAuth(true) !== 'authenticated') throw new Error('session')
    const next = typeof route.query.next === 'string' && route.query.next.startsWith('/')
      && !route.query.next.startsWith('//') ? route.query.next : undefined
    await router.replace(next ?? (auth.user?.role === 'ADMIN' ? '/admin/partners'
      : auth.user?.role === 'PARTNER' ? '/partner' : '/work-spaces'))
  } catch {
    demoError.value = '로그인하지 못했어요. 아이디와 비밀번호를 확인한 뒤 다시 시도해 주세요.'
  } finally {
    submitting.value = false
  }
}
const errorMessage = computed(() => {
  if (route.query.error === 'oauth_failed') return '카카오 로그인을 완료하지 못했어요. 다시 시도해 주세요.'
  if (route.query.error === 'auth_unavailable') return '로그인 상태를 확인할 수 없어요. 잠시 후 다시 시도해 주세요.'
  return null
})

function login(): void {
  startKakaoLogin(typeof route.query.next === 'string' ? route.query.next : undefined)
}
</script>

<template>
  <section
    aria-labelledby="login-title"
    class="card-white-base mx-auto grid max-w-4xl items-center overflow-hidden md:grid-cols-[11fr_9fr]"
  >
    <img
      :src="loginCharacters"
      alt="초록 담요 위에 나란히 앉은 노란 상자와 주황 상자 캐릭터"
      width="1000"
      height="638"
      class="h-auto w-full object-contain p-4"
    />
    <div class="p-8 md:py-20 md:pr-12">
      <h1 id="login-title" class="text-black-h1">우리 같이 이사해요</h1>
      <p class="mt-2 text-gray700-sub">로그인하고 새집 배치를 이어서 준비하세요.</p>
      <UiAlert v-if="errorMessage" variant="danger" class="mt-6">{{ errorMessage }}</UiAlert>
      <UiButton size="lg" class="mt-8 w-full" @click="login">카카오로 계속하기</UiButton>
      <form v-if="demoAvailable" class="mt-8 space-y-4" @submit.prevent="submitDemo">
        <h2 class="text-black-h2">시연 계정으로 로그인</h2>
        <p class="text-gray700-sub">demo-user: 일반 회원 · demo-partner-a/b: 승인 업체 · demo-admin: 관리자</p>
        <UiTextField v-model="loginId" label="아이디" autocomplete="username" required maxlength="60" />
        <UiTextField v-model="password" label="비밀번호" type="password" autocomplete="current-password" required maxlength="72" />
        <UiAlert v-if="demoError" variant="danger">{{ demoError }}</UiAlert>
        <UiButton type="submit" class="w-full" :disabled="submitting">{{ submitting ? '로그인 중…' : '시연 계정으로 로그인' }}</UiButton>
      </form>
    </div>
  </section>
</template>
