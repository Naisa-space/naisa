<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

import { UiAlert, UiButton } from '@naisa/ui'
import loginCharacters from '@naisa/ui/assets/login-characters.webp'

import { startKakaoLogin } from '@/features/kakao-login'

const route = useRoute()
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
      <p class="mt-4 text-center text-sm">
        <RouterLink to="/work-spaces/new" class="text-evergreen-a">
          로그인 없이 배치해 보기
        </RouterLink>
      </p>
    </div>
  </section>
</template>
