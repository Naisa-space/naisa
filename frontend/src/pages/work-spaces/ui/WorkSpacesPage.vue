<script setup lang="ts">
import { Trash2 } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiModal, UiSkeleton } from '@naisa/ui'
import characterPlan from '@naisa/ui/assets/character-plan.webp'
import { onMounted, ref, shallowRef } from 'vue'

import { useAuthStore } from '@/entities/user'
import {
  coverPage,
  fetchSharedWorkspaces,
  formatUpdatedAt,
  type SharedWorkspace,
  useWorkspaceStore,
  type Workspace,
  WorkspaceSnapshot,
} from '@/entities/workspace'

const library = useWorkspaceStore()
void library.load()

const auth = useAuthStore()
const shared = shallowRef<SharedWorkspace[]>([])
const sharedFailed = ref(false)
const ROLE_LABEL = { OWNER: '소유자', EDITOR: '편집 가능', VIEWER: '보기 전용' }

async function loadShared() {
  sharedFailed.value = false
  const status = await auth.checkAuth()
  sharedFailed.value = status === 'error'
  if (status !== 'authenticated' || !auth.user?.signupCompleted) return
  try {
    shared.value = await fetchSharedWorkspaces()
  } catch {
    sharedFailed.value = true
  }
}
onMounted(loadShared)

const target = ref<Workspace>()
const confirming = ref(false)
const removeFailed = ref(false)

function askRemove(workspace: Workspace) {
  target.value = workspace
  removeFailed.value = false
  confirming.value = true
}
async function remove() {
  if (!target.value) return
  try {
    await library.remove(target.value.id)
    confirming.value = false
  } catch {
    removeFailed.value = true
  }
}
</script>

<template>
  <div>
    <div class="flex flex-wrap items-center justify-between gap-4">
      <h1 class="text-black-h1">내 워크스페이스</h1>
      <RouterLink
        v-if="library.sorted.length || shared.length || sharedFailed"
        to="/work-spaces/new"
        class="btn btn-md btn-evergreen-primary"
      >
        새 워크스페이스
      </RouterLink>
    </div>

    <div v-if="library.status === 'loading'" class="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
      <UiSkeleton v-for="index in 3" :key="index" class="h-72" />
    </div>

    <UiAlert v-else-if="library.status === 'error'" variant="danger" class="mt-6 items-center">
      저장된 작업을 불러오지 못했어요
      <template #action>
        <UiButton size="sm" variant="dangerline" @click="library.load">다시 시도</UiButton>
      </template>
    </UiAlert>

    <UiEmptyState
      v-else-if="!library.sorted.length && !shared.length && !sharedFailed"
      class="py-20"
      :image="characterPlan"
      :image-height="160"
      title="아직 저장된 작업이 없어요"
      description="이사 갈 집마다 워크스페이스를 만들어 배치안을 비교해 보세요."
    >
      <RouterLink to="/work-spaces/new" class="btn btn-lg btn-evergreen-primary">
        새 워크스페이스
      </RouterLink>
    </UiEmptyState>

    <ul v-else-if="library.sorted.length" class="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
      <li
        v-for="workspace in library.sorted"
        :key="workspace.id"
        class="card-white-base relative overflow-hidden transition-colors hover:border-oilgreen"
      >
        <div class="h-52 bg-gray100">
          <WorkspaceSnapshot
            v-if="coverPage(workspace)"
            :page="coverPage(workspace)!"
            view="diagonal"
            :label="`${workspace.name} 배치 미리보기`"
          />
        </div>
        <div class="flex items-start gap-2 p-4">
          <div class="min-w-0 flex-1">
            <h2 class="truncate text-black-h3">
              <RouterLink :to="`/work-spaces/${workspace.id}`" class="after:absolute after:inset-0">
                {{ workspace.name }}
              </RouterLink>
            </h2>
            <p class="mt-1 text-gray500-small">
              페이지 {{ workspace.pages.length }}개 ·
              {{ formatUpdatedAt(workspace.updatedAt) }} 수정
            </p>
            <UiBadge variant="role" class="mt-3">소유자</UiBadge>
          </div>
          <button
            type="button"
            :aria-label="`${workspace.name} 삭제`"
            class="relative z-10 flex size-9 items-center justify-center rounded-button text-gray500 hover:bg-red50 hover:text-red600"
            @click="askRemove(workspace)"
          >
            <Trash2 class="size-4" aria-hidden="true" />
          </button>
        </div>
      </li>
    </ul>

    <UiAlert v-if="sharedFailed" variant="danger" class="mt-6 items-center">
      함께 작업하는 워크스페이스를 불러오지 못했어요
      <template #action>
        <UiButton size="sm" variant="dangerline" @click="loadShared">다시 시도</UiButton>
      </template>
    </UiAlert>
    <section v-else-if="shared.length" aria-labelledby="shared-title" class="mt-10">
      <h2 id="shared-title" class="text-black-h2">함께 작업하는 워크스페이스</h2>
      <ul class="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <li
          v-for="workspace in shared"
          :key="workspace.id"
          class="card-white-base relative p-4 transition-colors hover:border-oilgreen"
        >
          <h3 class="truncate text-black-h3">
            <RouterLink :to="`/work-spaces/${workspace.id}`" class="after:absolute after:inset-0">
              {{ workspace.name }}
            </RouterLink>
          </h3>
          <p class="mt-1 text-gray500-small">이사 예정일 {{ workspace.moveDate }}</p>
          <UiBadge variant="role" class="mt-3">{{ ROLE_LABEL[workspace.role] }}</UiBadge>
        </li>
      </ul>
    </section>

    <UiModal v-model:open="confirming" title="워크스페이스를 삭제할까요?">
      <p class="text-gray700-sub">
        ‘{{ target?.name }}’의 모든 페이지와 버전 기록이 사라지고 되돌릴 수 없어요.
      </p>
      <UiAlert v-if="removeFailed" variant="danger" class="mt-4">
        삭제하지 못했어요. 잠시 후 다시 시도해 주세요.
      </UiAlert>
      <template #actions>
        <UiButton variant="ghost" @click="confirming = false">취소</UiButton>
        <UiButton variant="danger" @click="remove">삭제하기</UiButton>
      </template>
    </UiModal>
  </div>
</template>
