<script setup lang="ts">
import { ArrowLeft, Pencil, Plus, Trash2 } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { computed, ref, watch } from 'vue'

import { type MovingItem, useMovingInventoryStore } from '@/entities/moving-inventory'
import { fetchSharedWorkspace, isSharedId } from '@/entities/workspace'
import { ImportOwnedFurnitureButton } from '@/features/import-owned-furniture'
import { DeleteMovingItemModal, MovingItemFormModal } from '@/features/manage-moving-item'
import { InclusionToggle } from '@/features/toggle-moving-inclusion'
import { MovingItemList } from '@/widgets/moving-item-list'

const { id } = defineProps<{ id: string }>()

const store = useMovingInventoryStore()
const projectName = ref('')
const serverProject = computed(() => isSharedId(id))
const projectId = computed(() => Number(id))
const inventory = computed(() => (store.projectId === projectId.value ? store.inventory : null))
/** 가져오기·변경 결과 안내. 실패해도 목록은 마지막 서버 상태를 유지한다. */
const notice = ref<{ variant: 'success' | 'danger'; message: string } | null>(null)

const loadErrorMessage = computed(() => {
  if (store.errorCode === 'PROJECT_403') return '이 프로젝트의 이삿짐 목록을 볼 권한이 없어요.'
  if (store.errorCode === 'PROJECT_404') return '프로젝트를 찾을 수 없어요. 삭제되었을 수 있어요.'
  return '이삿짐 목록을 불러오지 못했어요. 연결 상태를 확인하고 다시 시도해 주세요.'
})

function reload() {
  if (serverProject.value) void store.load(projectId.value)
}
const succeed = (message: string) => (notice.value = { variant: 'success', message })
const fail = (message: string) => (notice.value = { variant: 'danger', message })

const formOpen = ref(false)
const formItem = ref<MovingItem | null>(null)
const formFocus = ref<'dimensions' | undefined>()
const deleteOpen = ref(false)
const deleteItem = ref<MovingItem | null>(null)

function openForm(item: MovingItem | null = null, focus?: 'dimensions') {
  formItem.value = item
  formFocus.value = focus
  formOpen.value = true
}
function confirmDelete(item: MovingItem) {
  deleteItem.value = item
  deleteOpen.value = true
}

watch(
  () => id,
  () => {
    projectName.value = ''
    notice.value = null
    if (!serverProject.value) return
    reload()
    fetchSharedWorkspace(id)
      .then((project) => (projectName.value = project.name))
      .catch(() => undefined)
  },
  { immediate: true },
)
</script>

<template>
  <section aria-labelledby="moving-title">
    <RouterLink
      :to="{ name: 'workspace', params: { id } }"
      class="inline-flex items-center gap-1 text-gray700-psm hover:text-evergreen"
    >
      <ArrowLeft class="size-4" aria-hidden="true" />
      워크스페이스로 돌아가기
    </RouterLink>

    <header class="mt-4 flex flex-wrap items-end justify-between gap-4">
      <div>
        <div class="flex items-center gap-2">
          <UiBadge variant="role">이삿짐 목록</UiBadge>
          <span v-if="projectName" class="text-gray500-small">{{ projectName }}</span>
          <UiBadge v-if="inventory && !inventory.editable" variant="neutral">보기 전용</UiBadge>
        </div>
        <h1 id="moving-title" class="mt-3 text-black-h1">이삿짐 목록</h1>
        <p class="mt-2 text-gray700-sub">
          보유 가구와 직접 추가한 짐을 방별로 확인하고 예상 부피를 계산해요.
        </p>
      </div>
      <div v-if="inventory?.editable && inventory.items.length > 0" class="flex flex-wrap gap-2">
        <ImportOwnedFurnitureButton :project-id="projectId" variant="outline" @done="succeed" @failed="fail" />
        <UiButton @click="openForm()">
          <Plus class="size-4" aria-hidden="true" />
          박스·기타 추가
        </UiButton>
      </div>
    </header>

    <UiAlert v-if="!serverProject" variant="info" class="mt-6">
      이삿짐 목록은 서버에 저장한 워크스페이스에서 사용할 수 있어요.
    </UiAlert>

    <div
      v-else-if="store.status === 'loading' && !inventory"
      class="mt-6 grid gap-4"
      role="status"
      aria-label="이삿짐 목록을 불러오는 중"
    >
      <UiSkeleton class="h-28" />
      <UiSkeleton v-for="index in 2" :key="index" class="h-48" />
    </div>

    <UiAlert v-else-if="store.status === 'error' && !inventory" variant="danger" class="mt-6">
      {{ loadErrorMessage }}
      <template #action>
        <UiButton size="sm" variant="dangerline" @click="reload">다시 시도</UiButton>
      </template>
    </UiAlert>

    <template v-else-if="inventory">
      <UiAlert v-if="!inventory.editable" variant="info" class="mt-6">
        보기 권한으로 참여 중이라 목록과 예상 부피만 확인할 수 있어요.
      </UiAlert>
      <UiAlert v-if="notice" :variant="notice.variant" class="mt-6">
        {{ notice.message }}
        <template #action>
          <UiButton size="sm" variant="ghost" @click="notice = null">닫기</UiButton>
        </template>
      </UiAlert>

      <div v-if="inventory.items.length === 0" class="card-white-base mt-6 px-6 py-12">
        <UiEmptyState
          :image="characterClipboard"
          title="아직 이삿짐이 없어요"
          :description="inventory.editable
            ? '워크스페이스의 보유 가구를 가져오거나 박스·기타 짐을 직접 추가해 보세요.'
            : '편집 권한이 있는 참여자가 이삿짐을 등록하면 여기에 보여요.'"
        >
          <div v-if="inventory.editable" class="flex flex-wrap justify-center gap-2">
            <ImportOwnedFurnitureButton :project-id="projectId" @done="succeed" @failed="fail" />
            <UiButton variant="outline" @click="openForm()">
              <Plus class="size-4" aria-hidden="true" />
              박스·기타 추가
            </UiButton>
          </div>
        </UiEmptyState>
      </div>

      <MovingItemList v-else class="mt-6" :rooms="inventory.rooms" :items="inventory.items">
        <template v-if="inventory.editable" #actions="{ item }">
          <InclusionToggle :project-id="projectId" :item="item" @failed="fail" />
          <UiButton size="sm" variant="ghost" :aria-label="`${item.name} 수정`" @click="openForm(item)">
            <Pencil class="size-4" aria-hidden="true" />
          </UiButton>
          <UiButton size="sm" variant="ghost" :aria-label="`${item.name} 삭제`" @click="confirmDelete(item)">
            <Trash2 class="size-4" aria-hidden="true" />
          </UiButton>
        </template>
      </MovingItemList>

      <template v-if="inventory.editable">
        <MovingItemFormModal
          v-model:open="formOpen"
          :project-id="projectId"
          :rooms="inventory.rooms"
          :item="formItem"
          :focus="formFocus"
          @done="succeed"
          @failed="fail"
        />
        <DeleteMovingItemModal
          v-model:open="deleteOpen"
          :project-id="projectId"
          :item="deleteItem"
          @done="succeed"
          @failed="fail"
        />
      </template>
    </template>
  </section>
</template>
