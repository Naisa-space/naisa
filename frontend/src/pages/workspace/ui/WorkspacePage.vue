<script setup lang="ts">
import { PanelRightClose, PanelRightOpen } from '@lucide/vue'
import { UiAlert, UiButton } from '@naisa/ui'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  onBeforeRouteLeave,
  onBeforeRouteUpdate,
  type RouteLocationNormalized,
  useRoute,
  useRouter,
} from 'vue-router'

import { useAuthStore } from '@/entities/user'
import {
  fetchSharedWorkspace,
  isSharedId,
  type SharedWorkspace,
  useWorkspaceStore,
} from '@/entities/workspace'
import { takeFloorPlan } from '@/features/create-project'
import { SuggestionBar, useLayoutEditorStore } from '@/features/edit-layout'
import { InviteModal } from '@/features/invite-members'
import { LayoutShareModal } from '@/features/manage-layout-share'
import { FloorPlanModal } from '@/features/register-floor-plan'
import { ShareWorkspaceModal } from '@/features/share-workspace'
import { ApiClientError } from '@/shared/api'
import { confirmAction } from '@/shared/ui'
import { LayoutCanvas } from '@/widgets/layout-canvas'
import { WorkspaceHeader } from '@/widgets/workspace-header'
import { PageList } from '@/widgets/workspace-pages'
import {
  ChatLauncher,
  type PanelName,
  PlacementPanel,
  VersionPanel,
  WorkspaceMenu,
} from '@/widgets/workspace-panel'

const { id } = defineProps<{ id: string }>()
const route = useRoute()
const router = useRouter()
const library = useWorkspaceStore()
const editor = useLayoutEditorStore()
const panel = ref<PanelName>('placement')
const panelOpen = ref(true)
const registering = ref(false)
const sharing = ref(false)
const inviting = ref(false)
const layoutSharing = ref(false)
/** 추천안으로 저장하지 못한 이유. 다른 추천을 열면 지운다. */
const suggestionSaveError = ref<string>()
watch(
  () => editor.suggestion,
  () => (suggestionSaveError.value = undefined),
)
const auth = useAuthStore()
const moveFailed = ref(false)
/** 같은 요청으로 이미 만들어진 서버 프로젝트에 배치가 있어 옮기지 않았을 때 */
const moveSkipped = ref(false)
/** 프로젝트를 만들 때 고른 평면도. 처음 열 때 등록 창에 넣는다. */
const initialFloorPlan = ref<File>()
const state = ref<'loading' | 'ready' | 'missing' | 'forbidden' | 'error'>('loading')
const loginLink = computed(() => ({ path: '/login', query: { next: `/work-spaces/${id}` } }))

/** 다른 작업을 열거나 화면을 떠나면 바뀐다. 늦게 온 응답이 지금 작업을 바꾸지 않게 한다. */
let visit = 0
let unmounted = false

async function open() {
  const current = ++visit
  // 서버로 옮겨 주소만 바뀐 경우 편집 상태를 그대로 쓴다.
  if (state.value === 'ready' && editor.workspace?.id === id) return
  await editor.flush()
  if (current !== visit) return
  registering.value = false
  if (isSharedId(id)) return openShared()
  // 공동 편집 전에 이 브라우저에만 저장한 작업. 열어서 서버로 옮길 수 있다.
  await library.load()
  if (current !== visit) return
  const target = library.items.find((item) => item.id === id)
  if (library.status === 'error') state.value = 'error'
  else if (!target) state.value = 'missing'
  else {
    const pageId = route.query.page
    editor.open(target)
    openPage(pageId)
    state.value = 'ready'
  }
}
function openPage(pageId: unknown) {
  if (editor.pages.some((page) => page.id === pageId)) editor.openPage(String(pageId))
}

const toLogin = () => router.replace({ name: 'login', query: { next: `/work-spaces/${id}` } })

async function openShared() {
  const current = visit
  const pageId = route.query.page
  state.value = 'loading'
  try {
    const shared = await fetchSharedWorkspace(id)
    if (current !== visit) return
    if (String(shared.workspaceId) !== id) {
      state.value = 'missing'
      return
    }
    // 공동 편집 전에는 프로젝트의 배치를 이 브라우저에 저장했다. 서버가 비어 있으면 그 배치를 올린다.
    await library.load()
    if (current !== visit) return
    const local = library.items.find((item) => item.id === id)
    const opened = await editor.openShared(shared, local?.pages)
    if (current !== visit) return
    if (!opened) {
      if (editor.connection === 'login') await toLogin()
      else state.value = 'forbidden'
      return
    }
    openPage(pageId)
    state.value = 'ready'
    initialFloorPlan.value = takeFloorPlan(id)
    if (initialFloorPlan.value && !editor.readOnly) registering.value = true
  } catch (error) {
    if (current !== visit) return
    const status = error instanceof ApiClientError ? error.status : undefined
    if (status === 401) await toLogin()
    else state.value = status === 403 ? 'forbidden' : status === 404 ? 'missing' : 'error'
  }
}

/** 이 브라우저의 작업을 서버로 옮긴다. 서버에 모두 저장된 뒤에만 원래 작업을 지운다. */
async function moveToServer(shared: SharedWorkspace) {
  const source = editor.workspace
  if (!source) return
  const pageId = editor.page?.id
  const left = () => unmounted || editor.workspace?.id !== source.id
  moveFailed.value = false
  moveSkipped.value = false
  // 옮기는 동안 고친 내용이 빠지지 않도록 다 옮길 때까지 편집을 막는다.
  editor.locked = true
  try {
    await editor.flush()
    await library.copyRecords(source.id, String(shared.id))
  } catch {
    if (left()) return
    editor.locked = false
    moveFailed.value = true
    return
  }
  if (left()) return
  // 올린 페이지가 서버에 저장됐다는 답을 받은 뒤에만 원본을 지운다. 그 전에 떠나면 원본을 남긴다.
  const opened = await editor.openShared(shared, source.pages, () => void library.remove(source.id))
  if (editor.shared?.id !== shared.id) return
  if (!opened) {
    editor.open(source)
    moveFailed.value = true
    return
  }
  // 서버의 배치를 덮지 않는다. 이 브라우저의 작업으로 돌아가 원본을 그대로 둔다.
  if (editor.uploadSkipped === shared.id) {
    editor.open(source)
    openPage(pageId)
    moveSkipped.value = true
    return
  }
  openPage(pageId)
  await router.replace({ path: `/work-spaces/${shared.id}`, query: { page: pageId } })
}
watch(() => id, open, { immediate: true })

/** 새로고침하거나 주소를 열어도 같은 페이지가 나오게 한다. */
watch(
  () => editor.page?.id,
  (page) => {
    if (editor.workspace?.id === id && !editor.preview && state.value === 'ready')
      void router.replace({ query: { page } })
  },
)
// 버전 기록을 벗어나면 지금 작업으로 돌아온다.
watch(panel, (name) => {
  if (name !== 'history') editor.showVersion(undefined)
})

function onKeydown(event: KeyboardEvent) {
  const typing = event.target instanceof Element && event.target.closest('input, textarea, select')
  if (typing || event.code !== 'KeyZ' || !(event.ctrlKey || event.metaKey)) return
  event.preventDefault()
  if (event.shiftKey) editor.redo()
  else editor.undo()
}
const flush = () => void editor.flush()
/** 다른 탭에서 로그인하고 돌아오면 다시 연결한다. 이 탭에 남은 편집도 그때 보낸다. */
function resume() {
  if (editor.shared && editor.connection === 'login') editor.reconnect()
}
function warnUnsent(event: BeforeUnloadEvent) {
  if (editor.hasUnsent) event.preventDefault()
}
const LEAVE_WAIT = 2_000
/** 연결돼 있으면 방금 한 편집이 저장될 때까지 잠깐 기다리고, 그래도 남으면 물어본다. */
async function confirmLeave(to: RouteLocationNormalized) {
  if (to.params.id === editor.workspace?.id) return true
  if (editor.hasUnsent && editor.connection === 'online') {
    void editor.flush()
    await new Promise<void>((resolve) => {
      const finish = () => {
        stop()
        clearTimeout(timer)
        resolve()
      }
      const stop = watch(() => editor.hasUnsent && editor.connection === 'online', finish)
      const timer = setTimeout(finish, LEAVE_WAIT)
    })
  }
  if (!editor.hasUnsent) return true
  return confirmAction({
    title: '저장하지 못한 작업이 있어요',
    message: '아직 서버에 저장하지 못한 작업이 있어요. 나가면 사라져요.',
    confirmLabel: '나가기',
    cancelLabel: '머무르기',
    danger: true,
  })
}
onBeforeRouteLeave(confirmLeave)
onBeforeRouteUpdate(confirmLeave)

onMounted(() => {
  window.addEventListener('keydown', onKeydown)
  window.addEventListener('pagehide', flush)
  window.addEventListener('beforeunload', warnUnsent)
  window.addEventListener('online', editor.reconnect)
  window.addEventListener('focus', resume)
})
onBeforeUnmount(() => {
  visit++
  unmounted = true
  window.removeEventListener('keydown', onKeydown)
  window.removeEventListener('pagehide', flush)
  window.removeEventListener('beforeunload', warnUnsent)
  window.removeEventListener('online', editor.reconnect)
  window.removeEventListener('focus', resume)
  flush()
  editor.leave()
})
</script>

<template>
  <div v-if="state === 'ready'" class="flex h-dvh flex-col overflow-hidden">
    <WorkspaceHeader
      @share="sharing = true"
      @invite="inviting = true"
      @layout-share="layoutSharing = true"
    />
    <main
      class="grid min-h-0 flex-1 max-lg:grid-rows-[minmax(0,1fr)_auto_auto] lg:grid-cols-[auto_minmax(0,1fr)_auto] lg:grid-rows-[minmax(0,1fr)]"
    >
      <WorkspaceMenu
        v-model="panel"
        class="max-lg:order-3"
        :moving-inventory-to="isSharedId(id) ? { name: 'moving-inventory', params: { id } } : undefined"
        :quote-requests-to="isSharedId(id) ? { name: 'quote-requests', params: { id } } : undefined"
        @click="panelOpen = true"
      />
      <!-- 넓은 화면에서는 페이지 목록이 왼쪽, 좁으면 위에 놓인다. -->
      <div class="flex min-h-0 min-w-0 max-xl:flex-col">
        <PageList />
        <div class="relative flex min-h-0 min-w-0 flex-1">
          <LayoutCanvas class="flex-1" @register="registering = true" />
          <!-- 알림과 AI 추천 미리보기는 캔버스 위에 띄운다. 캔버스 위쪽 흐름에 끼우면 나타나고 사라질 때마다
               캔버스 높이가 바뀌어 평면도와 패널이 밀린다(Layout Shift, #197).
               넓은 화면에서는 오른쪽 아래 챗봇 버튼을 가리지 않게 비켜 둔다. -->
          <div
            class="pointer-events-none absolute right-4 bottom-4 left-4 z-20 flex flex-col items-center gap-2 lg:right-24"
          >
            <UiAlert
              v-if="moveSkipped"
              variant="danger"
              class="pointer-events-auto w-full max-w-3xl shadow-card"
            >
              서버 프로젝트에 이미 다른 배치가 있어 옮기지 않았어요. 작업은 이 브라우저에 그대로
              있어요.
              <template #action>
                <UiButton size="sm" variant="dangerline" @click="moveSkipped = false"
                  >닫기</UiButton
                >
              </template>
            </UiAlert>
            <UiAlert
              v-if="moveFailed"
              variant="danger"
              class="pointer-events-auto w-full max-w-3xl shadow-card"
            >
              서버로 옮기지 못했어요. 작업은 이 브라우저에 그대로 있어요.
              <template #action>
                <UiButton size="sm" variant="dangerline" @click="moveFailed = false">닫기</UiButton>
              </template>
            </UiAlert>
            <UiAlert
              v-if="editor.shared && editor.connection === 'login'"
              variant="danger"
              class="pointer-events-auto w-full max-w-3xl shadow-card"
            >
              로그인이 풀렸어요. 새 탭에서 로그인하고 돌아오면 이어서 저장돼요.
              <template #action>
                <RouterLink :to="loginLink" target="_blank" class="btn btn-sm btn-red600-dangerline"
                  >로그인하기</RouterLink
                >
              </template>
            </UiAlert>
            <UiAlert
              v-else-if="editor.shared && editor.connection === 'denied'"
              variant="danger"
              class="pointer-events-auto w-full max-w-3xl shadow-card"
            >
              이 워크스페이스에 접근할 수 없게 됐어요. 이후 작업은 저장되지 않아요.
            </UiAlert>
            <UiAlert
              v-else-if="editor.shared && editor.connection === 'offline'"
              variant="warning"
              class="pointer-events-auto w-full max-w-3xl shadow-card"
            >
              연결이 끊겨 다시 연결하는 중이에요. 지금 고친 내용은 연결되면 저장돼요.
            </UiAlert>
            <UiAlert
              v-if="editor.rejected"
              variant="danger"
              class="pointer-events-auto w-full max-w-3xl shadow-card"
            >
              저장할 수 없는 변경이 있어 되돌렸어요.
              <template #action>
                <UiButton size="sm" variant="dangerline" @click="editor.rejected = false"
                  >닫기</UiButton
                >
              </template>
            </UiAlert>
            <SuggestionBar
              v-if="editor.suggestionReport"
              class="pointer-events-auto max-h-[40dvh] w-full max-w-3xl overflow-y-auto shadow-card"
              :report="editor.suggestionReport"
              :can-apply="!editor.isViewer && !editor.locked"
              :save-error="suggestionSaveError"
              @apply="editor.applySuggestion"
              @save="suggestionSaveError = editor.saveSuggestionAsPage()"
              @cancel="editor.cancelSuggestion"
            />
          </div>
        </div>
      </div>
      <!-- 작은 화면에서는 아래 시트로 바뀐다. -->
      <aside class="relative border-gray200 bg-white max-lg:order-2 max-lg:border-t lg:border-l">
        <button
          type="button"
          :aria-expanded="panelOpen"
          :aria-label="panelOpen ? '작업 패널 접기' : '작업 패널 펼치기'"
          class="flex items-center justify-center text-gray700 max-lg:h-8 max-lg:w-full lg:absolute lg:top-1/2 lg:-left-7 lg:z-10 lg:h-14 lg:w-7 lg:-translate-y-1/2 lg:rounded-l-input lg:border lg:border-r-0 lg:border-gray200 lg:bg-white"
          @click="panelOpen = !panelOpen"
        >
          <component
            :is="panelOpen ? PanelRightClose : PanelRightOpen"
            class="size-4 max-lg:rotate-90"
            aria-hidden="true"
          />
        </button>
        <div v-show="panelOpen" class="max-lg:h-[42dvh] lg:h-full lg:w-panel">
          <!-- 보기 권한이면 입력과 버튼을 한꺼번에 막는다. -->
          <fieldset
            v-if="panel === 'placement'"
            :disabled="editor.isViewer || editor.locked"
            class="h-full min-w-0"
          >
            <PlacementPanel @register="registering = true" />
          </fieldset>
          <VersionPanel v-else />
        </div>
      </aside>
    </main>
    <!-- 넓은 화면에서 작업 패널이 열려 있으면 패널을 가리지 않게 왼쪽으로 비킨다. -->
    <ChatLauncher
      :project-id="editor.shared?.id ?? null"
      :offset-class="panelOpen ? 'lg:right-[calc(var(--spacing-panel)+1.5rem)]' : ''"
    />
    <FloorPlanModal
      v-if="editor.workspace && editor.page && !editor.readOnly"
      :key="editor.page.id"
      v-model:open="registering"
      :workspace-id="editor.workspace.id"
      :page="editor.page"
      :initial-file="initialFloorPlan"
      @complete="editor.applyFloorPlan"
    />
    <ShareWorkspaceModal
      v-if="editor.workspace && !editor.shared"
      v-model:open="sharing"
      :workspace="editor.workspace"
      @created="moveToServer"
    />
    <InviteModal
      v-if="editor.shared && auth.user"
      v-model:open="inviting"
      :workspace="editor.shared"
      :user-id="auth.user.id"
      @left="router.push('/work-spaces')"
    />
    <LayoutShareModal
      v-if="editor.shared?.role === 'OWNER'"
      v-model:open="layoutSharing"
      :project-id="editor.shared.id"
    />
  </div>

  <main v-else class="flex h-dvh flex-col items-center justify-center gap-4 p-6 text-center">
    <p v-if="state === 'loading'" role="status" class="text-gray700-sub">워크스페이스를 여는 중…</p>
    <template v-else>
      <h1 class="text-black-h2">
        {{
          {
            missing: '워크스페이스를 찾을 수 없어요',
            forbidden: '접근 권한이 없어요',
            error: '워크스페이스를 열지 못했어요',
          }[state]
        }}
      </h1>
      <p v-if="state === 'missing'" class="text-gray700-sub">
        삭제했거나 접근할 수 없는 프로젝트일 수 있어요.
      </p>
      <RouterLink to="/work-spaces" class="btn btn-md btn-evergreen-primary">
        내 워크스페이스로 가기
      </RouterLink>
    </template>
  </main>
</template>
