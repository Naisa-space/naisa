<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

import { startKakaoLogin } from '@/features/kakao-login'

const route = useRoute()
const errorMessage = computed(() => {
  if (route.query.error === 'oauth_failed') return '카카오 로그인을 완료하지 못했어요. 취소했거나 연결에 문제가 생겼다면 다시 시도해 주세요.'
  if (route.query.error === 'auth_unavailable') return '로그인 상태를 확인할 수 없어요. 잠시 후 다시 시도해 주세요.'
  return null
})

function login(): void {
  startKakaoLogin(typeof route.query.next === 'string' ? route.query.next : undefined)
}
</script>

<template>
  <section class="login-page page-card" aria-labelledby="login-title">
    <p class="eyebrow">새로운 공간, 나다운 시작</p>
    <h1 id="login-title" class="page-title">나이사에 오신 걸 환영해요</h1>
    <p class="page-description">카카오 계정으로 간편하게 시작하고, 내 공간을 미리 그려보세요.</p>
    <p v-if="errorMessage" class="error-message" role="alert">{{ errorMessage }}</p>
    <button class="kakao-button" type="button" @click="login"><span aria-hidden="true">●</span>카카오로 계속하기</button>
    <p class="login-note">로그인하면 보관함과 내 정보를 사용할 수 있어요.</p>
    <RouterLink class="back-link" to="/">서비스 소개로 돌아가기</RouterLink>
  </section>
</template>

<style scoped>
.login-page { max-width: 470px; margin: 72px auto; text-align: center; }
.eyebrow { margin: 0 0 14px; color: var(--color-primary); font-size: 13px; font-weight: 600; }
.page-title { font-size: 28px; line-height: 1.3; }
.page-description { margin-top: 12px; font-size: 15px; line-height: 1.7; }
.error-message { margin: 24px 0 0; padding: 14px; border: 1px solid var(--color-error); border-radius: 10px; color: var(--color-error); background: var(--color-error-bg); text-align: left; }
.kakao-button { display: flex; width: 100%; min-height: 52px; align-items: center; justify-content: center; gap: 10px; margin-top: 32px; border: 0; border-radius: 6px; color: #111; background: #fee500; font-weight: 700; cursor: pointer; }
.kakao-button:hover { filter: brightness(.97); }
.kakao-button span { font-size: 15px; }
.login-note { margin: 16px 0 0; color: var(--color-text-subtle); font-size: 12px; }
.back-link { display: inline-block; margin-top: 28px; color: var(--color-primary); font-size: 13px; }
@media (max-width: 520px) { .login-page { margin: 24px 20px; padding: 28px 20px; } }
</style>
