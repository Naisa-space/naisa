<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useAuthStore } from '@/entities/user'

const auth = useAuthStore()
onMounted(() => { void auth.checkAuth() })
const actionPath = computed(() => auth.status === 'authenticated'
  ? auth.user?.signupCompleted ? '/mypage' : '/signup/complete' : '/login')
const actionLabel = computed(() => auth.status === 'authenticated'
  ? auth.user?.signupCompleted ? '내 공간' : '가입 마무리' : '내 공간 시작하기')
</script>

<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="header-inner">
        <RouterLink class="brand" to="/" aria-label="나이사 홈"><span class="brand-mark" aria-hidden="true">··</span>나이사<small>NAISA</small></RouterLink>
        <nav class="app-nav" aria-label="주요 메뉴">
          <RouterLink to="/#home">서비스 소개</RouterLink>
          <RouterLink to="/#journey">이사 준비 과정</RouterLink>
          <RouterLink to="/#guide">남이사 AI</RouterLink>
        </nav>
        <RouterLink class="header-action" :to="actionPath">{{ actionLabel }}</RouterLink>
      </div>
    </header>
    <main><RouterView /></main>
  </div>
</template>

<style scoped>
.app-shell { min-height: 100vh; }
.app-header { background: var(--color-surface); border-bottom: 1px solid var(--color-border); }
.header-inner { max-width: 1240px; min-height: 72px; margin: auto; padding: 0 32px; display: flex; align-items: center; justify-content: space-between; gap: 24px; }
.brand { display: inline-flex; align-items: center; gap: 10px; color: var(--color-primary); font-size: 24px; font-weight: 700; text-decoration: none; white-space: nowrap; }
.brand small { margin-left: 4px; color: var(--color-text-subtle); font-size: 11px; font-weight: 500; letter-spacing: .08em; }
.brand-mark { width: 29px; height: 27px; display: grid; place-items: center; color: #fff; font-size: 21px; line-height: 1; background: var(--color-primary); border-radius: 7px; transform: rotate(-5deg); }
.app-nav { display: flex; gap: 32px; }
.app-nav a { color: var(--color-text-muted); font-size: 14px; text-decoration: none; }
.app-nav a:hover { color: var(--color-primary); }
.header-action { padding: 10px 18px; border: 1px solid var(--color-border); border-radius: var(--radius-button); color: var(--color-primary); font-size: 14px; font-weight: 600; text-decoration: none; white-space: nowrap; }
.header-action:hover { background: var(--color-secondary); }
@media (max-width: 780px) { .header-inner { padding: 0 20px; } .app-nav { display: none; } .brand small { display: none; } }
@media (max-width: 430px) { .header-action { padding: 9px 12px; font-size: 12px; } .brand { font-size: 21px; } }
</style>
