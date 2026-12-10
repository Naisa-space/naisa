<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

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
      ? next : '/mypage')
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 401) {
      auth.clearAuth()
      await router.replace({ name: 'login', query: { next: '/signup/complete' } })
      return
    }
    if (error instanceof ApiClientError && error.status === 409) {
      const status = await auth.checkAuth(true)
      if (status === 'authenticated' && auth.user?.signupCompleted) {
        await router.replace('/mypage')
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
  <section class="page-card signup-card" aria-labelledby="signup-title">
    <p class="eyebrow">마지막 한 걸음</p>
    <h1 id="signup-title" class="page-title">나이사에서 사용할 이름을 확인해 주세요</h1>
    <p class="page-description">카카오에서 받은 닉네임을 기본값으로 넣었어요. 함께 작업할 때 표시할 이름을 정하면 가입이 완료됩니다.</p>
    <form @submit.prevent="submit">
      <label for="signup-display-name">표시 이름 <span aria-hidden="true">*</span></label>
      <input id="signup-display-name" v-model="displayName" type="text" required maxlength="60" autocomplete="nickname" :disabled="saving" />
      <p class="field-help">1~60자 · 앞뒤 공백은 제외됩니다.</p>
      <label for="signup-email">카카오 이메일</label>
      <input id="signup-email" :value="auth.user?.email ?? ''" type="email" readonly aria-readonly="true" />
      <p class="field-help">이메일은 계정 식별이나 병합에 사용하지 않습니다.</p>
      <p v-if="errorMessage" class="error-message" role="alert">{{ errorMessage }}</p>
      <button class="primary-link submit-button" type="submit" :disabled="saving">{{ saving ? '가입 완료 중…' : '가입 완료하고 시작하기' }}</button>
    </form>
  </section>
</template>

<style scoped>
.signup-card { max-width: 520px; margin: 64px auto; }
.eyebrow { color: var(--color-primary); font-size: 13px; font-weight: 700; }
.page-title { font-size: 26px; line-height: 1.4; }
.page-description, .field-help { color: var(--color-text-muted); line-height: 1.6; }
form { margin-top: 30px; }
label { display: block; margin: 22px 0 8px; font-size: 14px; font-weight: 600; }
label span { color: var(--color-error); }
input { width: 100%; min-height: 44px; padding: 10px 12px; border: 1px solid var(--color-border); border-radius: 10px; background: var(--color-surface); color: var(--color-text); }
input[readonly] { background: var(--color-secondary); }
input:focus-visible { outline: 2px solid var(--color-primary); outline-offset: 2px; }
.field-help { font-size: 13px; margin: 8px 0; }
.error-message { color: var(--color-error); margin: 20px 0 0; }
.submit-button { width: 100%; margin-top: 28px; border: 0; cursor: pointer; }
button:disabled { opacity: .6; cursor: wait; }
@media (max-width: 560px) { .signup-card { margin: 24px 20px; padding: 28px 20px; } }
</style>
