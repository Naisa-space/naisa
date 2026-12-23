<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import characterWave from '@naisa/ui/assets/character-wave.webp'

import {
  getMibtQuestions,
  submitMibtAnswers,
  type MibtMode,
  type MibtQuestionSet,
} from '@/entities/mibt'
import { useAuthStore } from '@/entities/user'
import { MibtQuestionCard } from '@/features/answer-mibt-question'
import { ApiClientError } from '@/shared/api'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const mode = computed<MibtMode>(() => (route.params.mode === 'detailed' ? 'DETAILED' : 'QUICK'))
const questionSet = ref<MibtQuestionSet | null>(null)
const answers = reactive<Record<string, string>>({})
const currentIndex = ref(0)
const loading = ref(false)
const submitting = ref(false)
const errorMessage = ref('')

const currentQuestion = computed(() => questionSet.value?.questions[currentIndex.value])
const total = computed(() => questionSet.value?.totalCount ?? 0)
const answeredCount = computed(() => Object.keys(answers).length)
const currentAnswered = computed(() => {
  const question = currentQuestion.value
  return question ? !!answers[question.id] : false
})
const progress = computed(() => (total.value ? ((currentIndex.value + 1) / total.value) * 100 : 0))

async function loadQuestions(): Promise<void> {
  loading.value = true
  errorMessage.value = ''
  currentIndex.value = 0
  Object.keys(answers).forEach((key) => delete answers[key])
  try {
    questionSet.value = await getMibtQuestions(mode.value)
  } catch (error) {
    questionSet.value = null
    errorMessage.value =
      error instanceof ApiClientError
        ? error.message
        : '문항을 불러오지 못했어요. 다시 시도해 주세요.'
  } finally {
    loading.value = false
  }
}

function select(optionId: string): void {
  const question = currentQuestion.value
  if (question) answers[question.id] = optionId
}

function next(): void {
  if (currentAnswered.value && currentIndex.value < total.value - 1) currentIndex.value += 1
}

function previous(): void {
  if (currentIndex.value > 0) currentIndex.value -= 1
}

async function submit(): Promise<void> {
  if (!questionSet.value || submitting.value || answeredCount.value !== total.value) return
  submitting.value = true
  errorMessage.value = ''
  try {
    const result = await submitMibtAnswers(
      mode.value,
      questionSet.value.version,
      questionSet.value.questions.map((question) => ({
        questionId: question.id,
        optionId: answers[question.id]!,
      })),
    )
    await auth.checkAuth(true)
    await router.push({ name: 'mibt-result', params: { resultId: result.id } })
  } catch (error) {
    errorMessage.value =
      error instanceof ApiClientError
        ? error.message
        : '제출하지 못했어요. 선택한 응답은 그대로 두었으니 다시 시도해 주세요.'
  } finally {
    submitting.value = false
  }
}

watch(
  mode,
  () => {
    void loadQuestions()
  },
  { immediate: true },
)
</script>

<template>
  <div class="mx-auto max-w-4xl">
    <header class="mb-6">
      <div class="flex items-center justify-between gap-4 text-gray700-psm">
        <span>{{ mode === 'QUICK' ? '간편 검사' : '정밀 검사' }}</span>
        <span v-if="questionSet"
          >{{ currentIndex + 1 }} / {{ total }} · 응답 {{ answeredCount }}</span
        >
      </div>
      <!-- 진행률을 따라 캐릭터가 걸어간다. -->
      <div class="relative mt-3 h-10" aria-hidden="true">
        <img
          :src="characterWave"
          alt=""
          width="40"
          height="40"
          class="absolute bottom-0 size-10 -translate-x-1/2 object-contain transition-[left] duration-500 motion-reduce:transition-none"
          :style="{ left: `clamp(20px, ${progress}%, calc(100% - 20px))` }"
        />
      </div>
      <div
        class="mt-1 h-2 overflow-hidden rounded-full bg-gray200"
        role="progressbar"
        aria-label="검사 진행률"
        :aria-valuenow="currentIndex + 1"
        :aria-valuemin="1"
        :aria-valuemax="total || 1"
      >
        <div class="h-full bg-evergreen transition-[width]" :style="{ width: `${progress}%` }" />
      </div>
    </header>

    <section v-if="loading" class="card-white-base grid gap-4 p-8" aria-live="polite">
      <UiSkeleton class="h-8 w-2/3" />
      <UiSkeleton v-for="index in 4" :key="index" class="h-20 w-full" />
      <span class="sr-only">문항을 불러오는 중</span>
    </section>

    <section v-else-if="currentQuestion" class="card-white-base p-8 max-sm:p-5">
      <MibtQuestionCard
        :key="currentQuestion.id"
        :question="currentQuestion"
        :model-value="answers[currentQuestion.id]"
        :disabled="submitting"
        @update:model-value="select"
      />
      <UiAlert v-if="errorMessage" variant="danger" class="mt-6">{{ errorMessage }}</UiAlert>
      <div class="mt-8 flex items-center justify-between gap-3">
        <UiButton variant="ghost" :disabled="currentIndex === 0 || submitting" @click="previous"
          >이전</UiButton
        >
        <UiButton
          v-if="currentIndex < total - 1"
          :disabled="!currentAnswered || submitting"
          @click="next"
          >다음</UiButton
        >
        <UiButton
          v-else
          :disabled="answeredCount !== total"
          :loading="submitting"
          loading-text="결과 계산 중…"
          @click="submit"
          >결과 보기</UiButton
        >
      </div>
    </section>

    <section v-else class="card-white-base p-8 text-center" aria-live="polite">
      <UiAlert variant="danger">{{ errorMessage || '표시할 문항이 없어요.' }}</UiAlert>
      <UiButton class="mt-6" @click="loadQuestions">다시 불러오기</UiButton>
    </section>
  </div>
</template>
