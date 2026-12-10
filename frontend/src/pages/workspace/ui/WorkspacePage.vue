<script setup lang="ts">
import { PanelRightClose, PanelRightOpen } from '@lucide/vue'
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { fetchProject } from '@/entities/project'
import { useWorkspaceStore, type Workspace } from '@/entities/workspace'
import { useLayoutEditorStore } from '@/features/edit-layout'
import { ApiClientError } from '@/shared/api'
import { LayoutCanvas } from '@/widgets/layout-canvas'
import { WorkspaceHeader } from '@/widgets/workspace-header'
import { ChatPanel, type PanelName, PlacementPanel, WorkspaceMenu } from '@/widgets/workspace-panel'

const { id } = defineProps<{ id: string }>()
const router = useRouter()
const library = useWorkspaceStore()
const editor = useLayoutEditorStore()
const panel = ref<PanelName>('placement')
const panelOpen = ref(true)
const state = ref<'loading' | 'ready' | 'readonly' | 'missing' | 'forbidden' | 'error'>('loading')

async function open() {
  // 새 작업이 처음 저장되어 주소만 바뀐 경우 편집 상태를 그대로 쓴다.
  if (state.value === 'ready' && editor.workspace?.id === id) return
  await editor.flush()
  if (id === 'new' || !/^\d+$/.test(id)) {
    state.value = 'missing'
    return
  }
  state.value = 'loading'
  try {
    const project = await fetchProject(Number(id))
    if (String(project.workspaceId) !== id) {
      state.value = 'missing'
      return
    }
    await library.load()
    if (library.status === 'error') {
      state.value = 'error'
      return
    }
    const target = library.items.find((item) => item.id === id)
    if (project.role === 'VIEWER') {
      state.value = 'readonly'
      return
    }
    const now = new Date().toISOString()
    const workspace: Workspace = target ?? {
      id,
      name: project.name,
      createdAt: now,
      updatedAt: now,
      rooms: [],
      furniture: [],
    }
    editor.open(workspace)
    state.value = 'ready'
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 401) {
      await router.replace({ name: 'login', query: { next: `/work-spaces/${id}` } })
      return
    }
    state.value = error instanceof ApiClientError && error.status === 403
      ? 'forbidden'
      : error instanceof ApiClientError && error.status === 404 ? 'missing' : 'error'
  }
}
watch(() => id, open, { immediate: true })

watch(
  () => editor.saveState,
  (saveState) => {
    if (id === 'new' && saveState === 'saved' && editor.workspace)
      void router.replace(`/work-spaces/${editor.workspace.id}`)
  },
)

function onKeydown(event: KeyboardEvent) {
  const typing = event.target instanceof Element && event.target.closest('input, textarea, select')
  if (typing || event.code !== 'KeyZ' || !(event.ctrlKey || event.metaKey)) return
  event.preventDefault()
  if (event.shiftKey) editor.redo()
  else editor.undo()
}
const flush = () => void editor.flush()

onMounted(() => {
  window.addEventListener('keydown', onKeydown)
  window.addEventListener('pagehide', flush)
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown)
  window.removeEventListener('pagehide', flush)
  flush()
})
</script>

<template>
  <div v-if="state === 'ready'" class="flex h-dvh flex-col overflow-hidden">
    <WorkspaceHeader />
    <p role="status" class="bg-orange50 px-4 py-2 text-center text-gray700-psm">
      이 프로젝트의 공간 배치는 현재 브라우저에만 저장돼요. 다른 기기와 공유하려면 워크스페이스 서버 저장 기능이 필요해요.
    </p>
    <main
      class="grid min-h-0 flex-1 max-lg:grid-rows-[minmax(0,1fr)_auto_auto] lg:grid-cols-[auto_minmax(0,1fr)_auto] lg:grid-rows-[minmax(0,1fr)]"
    >
      <WorkspaceMenu v-model="panel" class="max-lg:order-3" @click="panelOpen = true" />
      <LayoutCanvas />
      <!-- 작은 화면에서는 아래 시트로 바뀐다. -->
      <aside class="relative border-gray200 bg-white max-lg:order-2 max-lg:border-t lg:border-l">
        <button
          type="button"
          :aria-expanded="panelOpen"
          :aria-label="panelOpen ? '작업 패널 접기' : '작업 패널 펼치기'"
          class="flex items-center justify-center text-gray700 hover:bg-gray100 max-lg:h-8 max-lg:w-full lg:absolute lg:top-1/2 lg:-left-7 lg:z-10 lg:h-14 lg:w-7 lg:-translate-y-1/2 lg:rounded-l-input lg:border lg:border-r-0 lg:border-gray200 lg:bg-white"
          @click="panelOpen = !panelOpen"
        >
          <component
            :is="panelOpen ? PanelRightClose : PanelRightOpen"
            class="size-4 max-lg:rotate-90"
            aria-hidden="true"
          />
        </button>
        <div v-show="panelOpen" class="max-lg:h-[42dvh] lg:h-full lg:w-panel">
          <PlacementPanel v-if="panel === 'placement'" />
          <ChatPanel v-else />
        </div>
      </aside>
    </main>
  </div>

  <main v-else class="flex h-dvh flex-col items-center justify-center gap-4 p-6 text-center">
    <p v-if="state === 'loading'" role="status" class="text-gray700-sub">워크스페이스를 여는 중…</p>
    <template v-else>
      <h1 class="text-black-h2">
        {{ state === 'readonly' ? '조회 전용 워크스페이스예요' : state === 'forbidden' ? '접근 권한이 없어요' : state === 'missing' ? '워크스페이스를 찾을 수 없어요' : '워크스페이스를 열지 못했어요' }}
      </h1>
      <p v-if="state === 'readonly'" class="text-gray700-sub">
        배치 데이터를 서버에서 읽어오는 기능이 연결되면 이 프로젝트를 조회할 수 있어요.
      </p>
      <p v-else-if="state === 'missing'" class="text-gray700-sub">
        삭제했거나 접근할 수 없는 프로젝트일 수 있어요.
      </p>
      <RouterLink to="/work-spaces" class="btn btn-md btn-evergreen-primary">
        내 워크스페이스로 가기
      </RouterLink>
    </template>
  </main>
</template>
