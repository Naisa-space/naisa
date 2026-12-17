<script setup lang="ts">
import { ArrowLeft } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiSkeleton } from '@naisa/ui'
import characterClipboard from '@naisa/ui/assets/character-clipboard.webp'
import { computed, ref, watch } from 'vue'

import { useMovingInventoryStore } from '@/entities/moving-inventory'
import { fetchSharedWorkspace, isSharedId } from '@/entities/workspace'
import { MovingItemList } from '@/widgets/moving-item-list'

const { id } = defineProps<{ id: string }>()

const store = useMovingInventoryStore()
const projectName = ref('')
const serverProject = computed(() => isSharedId(id))
const inventory = computed(() => (store.projectId === Number(id) ? store.inventory : null))

const loadErrorMessage = computed(() => {
  if (store.errorCode === 'PROJECT_403') return '이 프로젝트의 이삿짐 목록을 볼 권한이 없어요.'
  if (store.errorCode === 'PROJECT_404') return '프로젝트를 찾을 수 없어요. 삭제되었을 수 있어요.'
  return '이삿짐 목록을 불러오지 못했어요. 연결 상태를 확인하고 다시 시도해 주세요.'
})

function reload() {
  if (serverProject.value) void store.load(Number(id))
}

watch(
  () => id,
  () => {
    projectName.value = ''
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

      <div v-if="inventory.items.length === 0" class="card-white-base mt-6 px-6 py-12">
        <UiEmptyState
          :image="characterClipboard"
          title="아직 이삿짐이 없어요"
          :description="inventory.editable
            ? '워크스페이스의 보유 가구를 가져오거나 박스·기타 짐을 직접 추가해 보세요.'
            : '편집 권한이 있는 참여자가 이삿짐을 등록하면 여기에 보여요.'"
        />
      </div>

      <MovingItemList v-else class="mt-6" :rooms="inventory.rooms" :items="inventory.items" />
    </template>
  </section>
</template>
