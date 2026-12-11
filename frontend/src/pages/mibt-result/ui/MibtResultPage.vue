<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import { UiAlert, UiSkeleton } from '@naisa/ui'

import { getMibtResult, type MibtResult } from '@/entities/mibt'
import { ApiClientError } from '@/shared/api'

const route = useRoute()
const result = ref<MibtResult | null>(null)
const loading = ref(false)
const errorMessage = ref('')

async function loadResult(): Promise<void> {
  const resultId = Number(route.params.resultId)
  if (!Number.isSafeInteger(resultId) || resultId < 1) {
    errorMessage.value = '올바르지 않은 결과 주소예요.'
    return
  }
  loading.value = true
  errorMessage.value = ''
  try {
    result.value = await getMibtResult(resultId)
  } catch (error) {
    result.value = null
    errorMessage.value = error instanceof ApiClientError
      ? error.message : '검사 결과를 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

watch(() => route.params.resultId, () => { void loadResult() }, { immediate: true })
</script>

<template>
  <div class="mx-auto max-w-4xl">
    <section v-if="loading" class="card-white-base grid gap-4 p-8" aria-live="polite">
      <UiSkeleton class="mx-auto size-48" />
      <UiSkeleton class="mx-auto h-10 w-2/3" />
      <UiSkeleton class="mx-auto h-20 w-full" />
      <span class="sr-only">결과를 불러오는 중</span>
    </section>

    <section v-else-if="result" class="card-white-base overflow-hidden" aria-labelledby="result-title">
      <div class="grid items-center gap-8 p-8 md:grid-cols-[240px_1fr] max-sm:p-6">
        <img
          :src="result.recommendation.imageUrl"
          :alt="`${result.recommendation.name} 유형 무드보드`"
          width="480"
          height="480"
          class="mx-auto aspect-square w-full max-w-60 rounded-card bg-gray100 object-cover"
        />
        <div>
          <p class="text-evergreen-a">{{ result.mode === 'QUICK' ? '간단 검사' : '심층 검사' }} 결과 · {{ result.resultType }}</p>
          <h1 id="result-title" class="text-black-h1 mt-2">{{ result.recommendation.name }}</h1>
          <p class="text-gray700-sub mt-3">{{ result.recommendation.description }}</p>
          <p class="mt-5 text-black-h3">추천 스타일</p>
          <p class="text-gray700-psm mt-1">{{ result.recommendation.style }}</p>
          <ul class="mt-4 flex flex-wrap gap-2" aria-label="대표 키워드">
            <li v-for="keyword in result.recommendation.keywords" :key="keyword" class="rounded-full bg-green50 px-3 py-1 text-sm text-evergreen">{{ keyword }}</li>
          </ul>
        </div>
      </div>

      <div class="border-t border-gray200 bg-gray100 p-8 max-sm:p-6">
        <h2 class="text-black-h3">추천 색상</h2>
        <ul class="mt-3 flex flex-wrap gap-4">
          <li v-for="color in result.recommendation.colors" :key="color" class="flex items-center gap-2 text-gray700-psm">
            <span class="size-9 rounded-full border border-gray300" :style="{ backgroundColor: color }" aria-hidden="true" />
            {{ color }}
          </li>
        </ul>
        <p v-if="result.tiedTypes.length > 1" class="text-gray500-small mt-4">
          공동 선호 유형: {{ result.tiedTypes.join(', ') }} · 대표 유형은 고정 규칙으로 표시했어요.
        </p>
        <p class="text-gray500-small mt-2">완료: {{ new Date(result.completedAt).toLocaleString('ko-KR') }}</p>
      </div>
    </section>

    <section v-else class="card-white-base p-8 text-center" aria-live="polite">
      <UiAlert variant="danger">{{ errorMessage }}</UiAlert>
      <button type="button" class="btn btn-md btn-evergreen-primary mt-6" @click="loadResult">다시 불러오기</button>
    </section>

    <nav v-if="result" class="mt-6 flex flex-wrap justify-center gap-3" aria-label="검사 결과 다음 단계">
      <RouterLink to="/" class="btn btn-md btn-evergreen-primary">홈으로</RouterLink>
      <RouterLink :to="`/mibt/test/${result.mode === 'QUICK' ? 'quick' : 'detailed'}`" class="btn btn-md btn-green50-secondary">같은 검사 다시 하기</RouterLink>
      <RouterLink to="/mibt" class="btn btn-md btn-gray700-ghost">다른 검사 선택</RouterLink>
    </nav>
  </div>
</template>
