<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { UiAlert, UiButton, UiTextField } from '@naisa/ui'

import { useAuthStore } from '@/entities/user'
import { completeSignup } from '@/features/complete-signup'
import { ApiClientError } from '@/shared/api'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const displayName = ref(auth.user?.displayName ?? '')
const saving = ref(false)
const errorMessage = ref('')

async function submit(): Promise<void> {
  const name = displayName.value.trim()
  errorMessage.value = ''
  if (!name || name.length > 60) {
    errorMessage.value = '표시 이름은 1~60자로 입력해 주세요.'
    return
  }
  saving.value = true
  try {
    auth.setUser(await completeSignup(name))
    const next = typeof route.query.next === 'string' ? route.query.next : ''
    await router.replace(next.startsWith('/') && !next.startsWith('//') && next !== '/signup/complete'
      ? next : '/work-spaces')
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 401) {
      auth.clearAuth()
      await router.replace({ name: 'login', query: { next: '/signup/complete' } })
      return
    }
    if (error instanceof ApiClientError && error.status === 409) {
      const status = await auth.checkAuth(true)
      if (status === 'authenticated' && auth.user?.signupCompleted) {
        await router.replace('/work-spaces')
        return
      }
    }
    errorMessage.value = error instanceof ApiClientError ? error.message : '저장하지 못했어요. 다시 시도해 주세요.'
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <section class="card-white-base mx-auto max-w-xl p-8 max-sm:p-6" aria-labelledby="signup-title">
    <p class="text-evergreen-a">마지막 한 걸음</p>
    <h1 id="signup-title" class="text-black-h1 mt-2">나이사에서 사용할 이름을 확인해 주세요</h1>
    <p class="text-gray700-sub mt-3">카카오 닉네임을 기본값으로 넣었어요. 함께 작업할 때 표시할 이름을 정하면 가입이 완료됩니다.</p>
    <form class="mt-8 grid gap-5" @submit.prevent="submit">
      <UiTextField v-model="displayName" label="표시 이름 (필수)" type="text" required maxlength="60" autocomplete="nickname" :disabled="saving" hint="1~60자 · 앞뒤 공백은 제외됩니다." />
      <UiTextField :model-value="auth.user?.email ?? ''" label="카카오 이메일" type="email" readonly hint="이메일은 계정 식별이나 병합에 사용하지 않습니다." />
      <UiAlert v-if="errorMessage" variant="danger">{{ errorMessage }}</UiAlert>
      <UiButton type="submit" size="lg" class="w-full" :loading="saving" loading-text="가입 완료 중…">가입 완료하고 시작하기</UiButton>
    </form>
  </section>
</template>
