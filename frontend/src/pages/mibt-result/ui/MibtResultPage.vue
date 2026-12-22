<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import { UiAlert, UiButton, UiSelect, UiSkeleton } from '@naisa/ui'

import { applyMibtToProject, getMibtHistory, getMibtResult, type MibtResult } from '@/entities/mibt'
import { useProjectStore } from '@/entities/project'
import { ApiClientError } from '@/shared/api'
import { backendUrl } from '@/shared/config'

const route = useRoute()
const result = ref<MibtResult | null>(null)
const history = ref<MibtResult[]>([])
const projects = useProjectStore()
const selectedProjectId = ref('')
const loading = ref(false)
const applying = ref(false)
const errorMessage = ref('')
const applyError = ref('')
const appliedMessage = ref('')
const historyError = ref('')
const failedImages = ref<Record<string, boolean>>({})
const ownedProjects = computed(() => projects.items.filter((project) => project.role === 'OWNER'))
const rankedTypes = computed(
  () =>
    result.value?.preference.types
      .slice()
      .sort(
        (a, b) =>
          (result.value?.preference.scores[b.id] ?? 0) -
            (result.value?.preference.scores[a.id] ?? 0) || a.id.localeCompare(b.id),
      ) ?? [],
)

async function loadHistory(): Promise<void> {
  historyError.value = ''
  try {
    history.value = await getMibtHistory()
  } catch {
    historyError.value = '검사 이력을 불러오지 못했어요.'
  }
}

async function loadResult(): Promise<void> {
  const resultId = Number(route.params.resultId)
  result.value = null
  appliedMessage.value = ''
  applyError.value = ''
  selectedProjectId.value = ''
  if (!Number.isSafeInteger(resultId) || resultId < 1) {
    errorMessage.value = '올바르지 않은 결과 주소예요.'
    return
  }
  loading.value = true
  errorMessage.value = ''
  try {
    result.value = await getMibtResult(resultId)
    void loadHistory()
  } catch (error) {
    errorMessage.value =
      error instanceof ApiClientError ? error.message : '검사 결과를 불러오지 못했어요.'
  } finally {
    loading.value = false
  }
}

async function apply(): Promise<void> {
  if (!result.value || !selectedProjectId.value || applying.value) return
  applying.value = true
  applyError.value = ''
  appliedMessage.value = ''
  try {
    await applyMibtToProject(Number(selectedProjectId.value), result.value.id)
    appliedMessage.value =
      '프로젝트의 인테리어 추천 기준으로 저장했어요. 남이사에게 취향에 맞는 추천을 요청해 보세요.'
  } catch (error) {
    applyError.value =
      error instanceof ApiClientError
        ? error.message
        : '취향을 적용하지 못했어요. 다시 시도해 주세요.'
  } finally {
    applying.value = false
  }
}

watch(
  () => route.params.resultId,
  () => {
    void loadResult()
  },
  { immediate: true },
)
</script>

<template>
  <div class="mx-auto max-w-4xl">
    <section v-if="loading" class="card-white-base grid gap-4 p-8" aria-live="polite">
      <UiSkeleton class="mx-auto size-48" />
      <UiSkeleton class="mx-auto h-10 w-2/3" />
      <UiSkeleton class="mx-auto h-20 w-full" />
      <span class="sr-only">결과를 불러오는 중</span>
    </section>

    <template v-else-if="result">
      <section class="card-white-base p-8 max-sm:p-5" aria-labelledby="result-title">
        <p class="text-evergreen-a">
          {{ result.mode === 'QUICK' ? '간편 검사' : '정밀 검사' }} · v{{ result.testVersion }}
        </p>
        <h1 id="result-title" class="text-black-h1 mt-2">
          {{ result.tiedTypes.length > 1 ? '나의 공동 대표 취향' : '나의 인테리어 취향' }}
        </h1>
        <p v-if="result.tiedTypes.length > 1" class="text-gray700-psm mt-3">
          같은 최고 일치도를 가진 유형들이에요. 모두 동등한 대표 취향이에요.
        </p>
        <article
          v-for="type in result.preference.primaryTypes"
          :key="type.id"
          class="mt-6 grid items-start gap-6 sm:grid-cols-[200px_1fr]"
        >
          <img
            v-if="!failedImages[type.id]"
            :src="backendUrl(type.imageUrl)"
            :alt="`${type.name} 유형의 인테리어 예시`"
            width="382"
            height="339"
            loading="lazy"
            decoding="async"
            class="aspect-[1.13] w-full rounded-card bg-gray100 object-contain"
            @error="failedImages[type.id] = true"
          />
          <div
            v-else
            role="img"
            :aria-label="type.name"
            class="grid aspect-[1.13] place-items-center rounded-card bg-gray100 p-4 text-gray700-psm"
          >
            대표 이미지를 불러오지 못했어요.
          </div>
          <div>
            <h2 class="text-black-h2">{{ type.name }}</h2>
            <p class="text-gray700-sub mt-2">{{ type.description }}</p>
            <h3 class="text-black-h3 mt-4">추천 스타일</h3>
            <p class="text-gray700-psm mt-1">{{ type.style }}</p>
            <h3 class="text-black-h3 mt-4">추천 소재</h3>
            <p class="text-gray700-psm mt-1">{{ type.materials.join(' · ') }}</p>
            <ul class="mt-4 flex flex-wrap gap-2" aria-label="추천 가구 및 인테리어 키워드">
              <li
                v-for="keyword in type.keywords"
                :key="keyword"
                class="rounded-full bg-green50 px-3 py-1 text-sm text-evergreen"
              >
                {{ keyword }}
              </li>
            </ul>
            <h3 class="text-black-h3 mt-4">추천 색상</h3>
            <ul class="mt-3 flex flex-wrap gap-3">
              <li
                v-for="color in type.colors"
                :key="color"
                class="flex items-center gap-2 text-gray700-psm"
              >
                <span
                  class="size-7 rounded-full border border-gray300"
                  :style="{ backgroundColor: color }"
                  aria-hidden="true"
                />{{ color }}
              </li>
            </ul>
          </div>
        </article>
        <p class="text-gray500-small mt-6">
          완료: {{ new Date(`${result.completedAt}Z`).toLocaleString('ko-KR') }} · 검사 결과가 내
          계정에 저장되었어요.
        </p>
        <p class="text-gray500-small mt-2">이미지는 AI로 생성한 인테리어 예시예요.</p>
      </section>

      <section class="card-white-base mt-6 p-8 max-sm:p-5" aria-labelledby="scores-title">
        <h2 id="scores-title" class="text-black-h2">유형별 취향 일치도</h2>
        <p class="text-gray700-psm mt-2">
          각 유형과 얼마나 가까운지 나타내요. 확률이 아니며 전체 합이 100이 될 필요는 없어요.
        </p>
        <p v-if="!Object.keys(result.preference.scores).length" class="text-gray700-psm mt-4">
          이전 검사에는 일치도가 저장되지 않았어요. 당시 결과를 보존하며 다시 계산하지 않아요.
        </p>
        <ul v-else class="mt-5 grid gap-4 sm:grid-cols-2">
          <li v-for="type in rankedTypes" :key="type.id">
            <div class="flex items-start justify-between gap-2 text-gray700-psm">
              <span>{{ type.name }}</span
              ><strong>{{ result.preference.scores[type.id]?.toFixed(2) }}점</strong>
            </div>
            <div class="mt-2 h-2 overflow-hidden rounded-full bg-gray200" aria-hidden="true">
              <div
                class="h-full bg-evergreen"
                :style="{ width: `${result.preference.scores[type.id]}%` }"
              />
            </div>
          </li>
        </ul>
        <h3 class="text-black-h3 mt-6">보조 · 유사 유형</h3>
        <p v-if="!result.preference.secondaryTypes.length" class="text-gray700-psm mt-2">
          대표 취향과 10점 이내인 다른 유형이 없어요.
        </p>
        <ul v-else class="mt-3 grid gap-3 sm:grid-cols-2">
          <li
            v-for="type in result.preference.secondaryTypes"
            :key="type.id"
            class="rounded-card bg-green50 p-4"
          >
            <strong class="text-evergreen">{{ type.name }}</strong>
            <p class="text-gray700-psm mt-1">{{ type.style }} · {{ type.materials.join(', ') }}</p>
          </li>
        </ul>
      </section>

      <section class="card-white-base mt-6 p-8 max-sm:p-5" aria-labelledby="apply-title">
        <h2 id="apply-title" class="text-black-h2">기존 프로젝트에 취향 적용하기</h2>
        <p class="text-gray700-psm mt-2">
          적용하면 프로젝트 참여자와 이 취향을 공유하고 AI 인테리어 추천 기준으로 사용해요. 가구
          배치와 공간 설정은 그대로 유지해요.
        </p>
        <UiButton
          v-if="projects.status === 'idle' || projects.status === 'error'"
          class="mt-4"
          @click="projects.load(0)"
          >프로젝트 불러오기</UiButton
        >
        <p v-else-if="projects.status === 'loading'" class="text-gray700-psm mt-4" role="status">
          프로젝트를 불러오는 중…
        </p>
        <template v-else>
          <label for="mibt-project" class="mt-4 block text-gray700-psm">소유한 프로젝트 선택</label>
          <UiSelect
            id="mibt-project"
            v-model="selectedProjectId"
            :disabled="applying"
            class="mt-2 w-full"
            placeholder="프로젝트를 선택해 주세요"
            :options="ownedProjects.map(project => ({ value: String(project.id), label: project.name }))"
          />
          <p v-if="!ownedProjects.length" class="text-gray700-psm mt-3">
            이 페이지에 소유한 프로젝트가 없어요.
          </p>
          <div v-if="projects.totalPages > 1" class="mt-3 flex items-center gap-3">
            <UiButton
              variant="ghost"
              :disabled="projects.page === 0 || applying"
              @click="projects.load(projects.page - 1)"
              >이전 프로젝트</UiButton
            >
            <span class="text-gray700-psm"
              >{{ projects.page + 1 }} / {{ projects.totalPages }}</span
            >
            <UiButton
              variant="ghost"
              :disabled="projects.page + 1 >= projects.totalPages || applying"
              @click="projects.load(projects.page + 1)"
              >다음 프로젝트</UiButton
            >
          </div>
          <UiButton class="mt-4" :disabled="!selectedProjectId" :loading="applying" @click="apply"
            >선택한 프로젝트에 적용</UiButton
          >
        </template>
        <UiAlert v-if="applyError" variant="danger" class="mt-4">{{ applyError }}</UiAlert>
        <p v-if="appliedMessage" role="status" class="text-gray700-psm mt-4">
          {{ appliedMessage }}
        </p>
      </section>

      <section class="card-white-base mt-6 p-8 max-sm:p-5" aria-labelledby="history-title">
        <h2 id="history-title" class="text-black-h2">내 검사 이력</h2>
        <template v-if="historyError"
          ><UiAlert variant="danger" class="mt-4">{{ historyError }}</UiAlert
          ><UiButton class="mt-3" @click="loadHistory">이력 다시 불러오기</UiButton></template
        >
        <ul v-else class="mt-4 grid gap-3">
          <li v-for="entry in history" :key="entry.id">
            <RouterLink :to="`/mibt/results/${entry.id}`" class="text-evergreen underline"
              >{{ entry.mode === 'QUICK' ? '간편' : '정밀' }} v{{ entry.testVersion }} ·
              {{ entry.preference.primaryTypes.map((type) => type.name).join(' · ') }} ·
              {{ new Date(`${entry.completedAt}Z`).toLocaleString('ko-KR') }}</RouterLink
            >
          </li>
        </ul>
      </section>
      <nav class="mt-6 flex flex-wrap justify-center gap-3" aria-label="검사 결과 다음 단계">
        <RouterLink
          v-if="result.mode === 'QUICK'"
          to="/mibt/test/detailed"
          class="btn btn-md btn-evergreen-primary"
          >정밀 검사로 더 알아보기</RouterLink
        >
        <RouterLink to="/" class="btn btn-md btn-green50-secondary">홈으로</RouterLink>
        <RouterLink
          :to="`/mibt/test/${result.mode === 'QUICK' ? 'quick' : 'detailed'}`"
          class="btn btn-md btn-green50-secondary"
          >같은 검사 다시 하기</RouterLink
        >
        <RouterLink to="/mibt" class="btn btn-md btn-gray700-ghost">다른 검사 선택</RouterLink>
      </nav>
    </template>
    <section v-else class="card-white-base p-8 text-center" aria-live="polite">
      <UiAlert variant="danger">{{ errorMessage }}</UiAlert>
      <UiButton class="mt-6" @click="loadResult">다시 불러오기</UiButton>
    </section>
  </div>
</template>
