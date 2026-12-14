<script setup lang="ts">
import { UiAlert, UiButton, UiSkeleton } from '@naisa/ui'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

import { fetchPublicLayoutShare, type PublicLayoutShare } from '@/entities/layout-share'
import { ApiClientError } from '@/shared/api'
import { BrandLogo } from '@/shared/ui'

const { token } = defineProps<{ token: string }>()
const state = ref<'loading' | 'ready' | 'expired' | 'revoked' | 'invalid' | 'error'>('loading')
const layout = ref<PublicLayoutShare>()
const selectedPageId = ref('')

const selectedPage = computed(() =>
  layout.value?.pages.find((page) => page.id === selectedPageId.value),
)

let referrerMeta: HTMLMetaElement | null = null
let previousReferrer: string | null = null

async function load() {
  state.value = 'loading'
  try {
    layout.value = await fetchPublicLayoutShare(token)
    selectedPageId.value = layout.value.pages[0]?.id ?? ''
    state.value = 'ready'
  } catch (error) {
    if (!(error instanceof ApiClientError)) {
      state.value = 'error'
      return
    }
    if (error.code === 'SHARE_EXPIRED') state.value = 'expired'
    else if (error.code === 'SHARE_REVOKED') state.value = 'revoked'
    else if (error.code === 'SHARE_404') state.value = 'invalid'
    else state.value = 'error'
  }
}

onMounted(() => {
  referrerMeta = document.querySelector('meta[name="referrer"]')
  if (referrerMeta) previousReferrer = referrerMeta.getAttribute('content')
  else {
    referrerMeta = document.createElement('meta')
    referrerMeta.name = 'referrer'
    document.head.append(referrerMeta)
  }
  referrerMeta.content = 'no-referrer'
  void load()
})

onBeforeUnmount(() => {
  if (!referrerMeta) return
  if (previousReferrer === null) referrerMeta.remove()
  else referrerMeta.content = previousReferrer
})
</script>

<template>
  <div class="min-h-screen bg-gray100 text-gray900">
    <header class="border-b border-gray200 bg-white px-4 py-3">
      <div class="mx-auto flex max-w-content items-center justify-between">
        <BrandLogo />
        <span class="text-sm font-semibold text-gray700">조회 전용 배치도</span>
      </div>
    </header>

    <main class="mx-auto max-w-content px-4 py-6 sm:py-10">
      <div v-if="state === 'loading'" class="space-y-4" aria-label="공유 배치도 불러오는 중">
        <UiSkeleton class="h-10 w-64" />
        <UiSkeleton class="h-[55vh] w-full" />
      </div>

      <UiAlert v-else-if="state !== 'ready'" variant="danger">
        <template v-if="state === 'expired'">공유 링크의 유효기간이 지났어요.</template>
        <template v-else-if="state === 'revoked'">공유가 종료된 링크예요.</template>
        <template v-else-if="state === 'invalid'">유효하지 않은 공유 링크예요.</template>
        <template v-else>배치도를 불러오지 못했어요. 잠시 후 다시 시도해 주세요.</template>
        <template v-if="state === 'error'" #action>
          <UiButton size="sm" variant="dangerline" @click="load">다시 시도</UiButton>
        </template>
      </UiAlert>

      <template v-else-if="layout">
        <div class="mb-5 flex flex-wrap items-end justify-between gap-4">
          <div>
            <p class="text-sm text-gray700-sub">저장 버전 {{ layout.version.versionNo }}</p>
            <h1 class="mt-1 text-2xl font-bold">공유 배치도</h1>
          </div>
          <label v-if="layout.pages.length > 1" class="text-sm font-semibold text-gray700">
            공간
            <select v-model="selectedPageId" class="input-white-base ml-2">
              <option v-for="page in layout.pages" :key="page.id" :value="page.id">
                {{ page.name }}
              </option>
            </select>
          </label>
        </div>

        <section class="rounded-card border border-gray200 bg-white p-5">
          <h2 class="font-semibold">{{ selectedPage?.name ?? '공간 없음' }}</h2>
          <p class="mt-3 text-sm text-gray700-sub">
            저장된 배치도를 조회 전용으로 표시합니다. 3D 배치도와 현장 가이드는 다음 영역에서 확인할 수 있어요.
          </p>
        </section>
      </template>
    </main>
  </div>
</template>
