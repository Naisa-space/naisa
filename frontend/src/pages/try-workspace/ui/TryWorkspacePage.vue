<script setup lang="ts">
import { ArrowLeft, Sparkles } from '@lucide/vue'
import { UiAlert, UiButton } from '@naisa/ui'
import { onMounted, ref } from 'vue'

import { createPage, createSamplePlan } from '@/entities/workspace'
import { useLayoutEditorStore } from '@/features/edit-layout'
import { LayoutCanvas } from '@/widgets/layout-canvas'
import { PlacementPanel } from '@/widgets/workspace-panel'

/**
 * 로그인 없이 써 보는 예시 공간. 거실·침실 예시에 가구를 옮기고 더해 볼 수 있다.
 * 편집기는 체험 모드(openDemo)라 이 브라우저에도 저장하지 않고, 페이지를 떠나면 사라진다.
 */
const START_ROUTE = { path: '/login', query: { next: '/work-spaces' } }

const editor = useLayoutEditorStore()
const needsLogin = ref(false)

function openSample() {
  const now = new Date().toISOString()
  editor.openDemo({
    id: 'demo',
    name: '예시 집',
    createdAt: now,
    updatedAt: now,
    pages: [createPage('예시 집', createSamplePlan())],
  })
  needsLogin.value = false
}

onMounted(openSample)
</script>

<template>
  <div class="flex h-dvh flex-col bg-white">
    <header class="flex items-center justify-between gap-3 border-b border-gray200 px-4 py-3">
      <div class="flex min-w-0 items-center gap-3">
        <RouterLink to="/" class="text-gray700" aria-label="메인으로">
          <ArrowLeft class="size-5" aria-hidden="true" />
        </RouterLink>
        <h1 class="truncate text-black-h3">예시 공간 체험하기</h1>
        <span class="badge badge-green50-role max-sm:hidden">저장되지 않아요</span>
      </div>
      <div class="flex shrink-0 items-center gap-2">
        <UiButton size="sm" variant="ghost" @click="openSample">처음 상태로</UiButton>
        <RouterLink :to="START_ROUTE" class="btn btn-sm btn-evergreen-primary">
          <Sparkles class="size-4" aria-hidden="true" /> 내 프로젝트 만들기
        </RouterLink>
      </div>
    </header>
    <UiAlert variant="info" class="rounded-none">
      가구를 끌어 옮기고, 오른쪽에서 가구를 더해 보세요. 겹치거나 문을 막으면 바로 알려 드려요. 체험한 내용은
      저장되지 않아요.
    </UiAlert>
    <UiAlert v-if="needsLogin" variant="warning" class="rounded-none">
      평면도 등록은 로그인한 뒤 내 프로젝트에서 할 수 있어요.
      <template #action>
        <UiButton size="sm" variant="ghost" @click="needsLogin = false">닫기</UiButton>
      </template>
    </UiAlert>
    <main class="grid min-h-0 flex-1 max-lg:grid-rows-[minmax(0,1fr)_42dvh] lg:grid-cols-[minmax(0,1fr)_auto]">
      <LayoutCanvas v-if="editor.workspace" class="min-h-0" @register="needsLogin = true" />
      <aside class="min-h-0 border-gray200 max-lg:border-t lg:w-panel lg:border-l">
        <PlacementPanel v-if="editor.workspace" @register="needsLogin = true" />
      </aside>
    </main>
  </div>
</template>
