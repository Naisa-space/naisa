<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { UiAlert, UiButton } from '@naisa/ui'

import { skipMibtOnboarding } from '@/entities/mibt'
import { useAuthStore } from '@/entities/user'
import { ApiClientError } from '@/shared/api'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const isOnboarding = computed(() => route.name === 'mibt-onboarding')
const skipping = ref(false)
const errorMessage = ref('')

async function skip(): Promise<void> {
  skipping.value = true
  errorMessage.value = ''
  try {
    await skipMibtOnboarding()
    await auth.checkAuth(true)
    await router.replace('/')
  } catch (error) {
    errorMessage.value =
      error instanceof ApiClientError
        ? error.message
        : '건너뛰기 상태를 저장하지 못했어요. 다시 시도해 주세요.'
  } finally {
    skipping.value = false
  }
}
</script>

<template>
  <div class="mx-auto max-w-4xl">
    <section class="card-white-base p-8 text-center max-sm:p-6" aria-labelledby="mibt-title">
      <p class="text-evergreen-a">MIBT 인테리어 선호도 검사</p>
      <h1 id="mibt-title" class="text-black-h1 mt-2">
        {{
          isOnboarding ? '먼저 내 공간 취향을 알아볼까요?' : '나에게 어울리는 인테리어를 찾아보세요'
        }}
      </h1>
      <p class="text-gray700-sub mx-auto mt-3 max-w-2xl">
        사진과 문장을 고르면 12가지 유형 중 가까운 취향과 추천 스타일·색상을 알려 드려요. 검사
        결과는 내 정보에서 언제든 다시 볼 수 있어요.
      </p>
      <UiAlert v-if="errorMessage" variant="danger" class="mt-6">{{ errorMessage }}</UiAlert>
    </section>

    <div class="mt-6 grid gap-4 md:grid-cols-2">
      <article class="card-white-base flex flex-col p-6">
        <p class="text-evergreen-a">간편 검사 · 10문항</p>
        <h2 class="text-black-h2 mt-2">빠르게 취향 찾기</h2>
        <p class="text-gray700-psm mt-2 grow">
          가입 온보딩과 같은 문항으로 약 2분 안에 결과를 확인해요.
        </p>
        <RouterLink
          :to="{
            name: 'mibt-test',
            params: { mode: 'quick' },
            query: isOnboarding ? { onboarding: '1' } : {},
          }"
          class="btn btn-lg btn-evergreen-primary mt-6"
          >간편 검사 시작</RouterLink
        >
      </article>

      <article v-if="!isOnboarding" class="card-white-base flex flex-col p-6">
        <p class="text-evergreen-a">정밀 검사 · 30문항</p>
        <h2 class="text-black-h2 mt-2">이미지로 자세히 찾기</h2>
        <p class="text-gray700-psm mt-2 grow">
          공간·가구·재료 이미지를 포함한 질문으로 취향을 더 세밀하게 살펴봐요.
        </p>
        <RouterLink
          :to="{ name: 'mibt-test', params: { mode: 'detailed' } }"
          class="btn btn-lg btn-green50-secondary mt-6"
          >정밀 검사 시작</RouterLink
        >
      </article>
    </div>

    <div v-if="isOnboarding" class="mt-6 text-center">
      <UiButton variant="ghost" :loading="skipping" @click="skip">건너뛰고 홈으로</UiButton>
    </div>
    <div v-else-if="auth.user?.latestMibtResult" class="mt-6 text-center">
      <RouterLink
        :to="`/mibt/results/${auth.user.latestMibtResult.id}`"
        class="btn btn-md btn-gray700-ghost"
        >최근 결과 다시 보기</RouterLink
      >
    </div>
  </div>
</template>
