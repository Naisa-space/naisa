<script setup lang="ts">
import { formatUpdatedAt, type Workspace, WorkspaceSnapshot } from '@/entities/workspace'

/** 작업 중인 워크스페이스를 여러 방향에서 보여 준다. 여기서는 편집하지 않는다. */
defineProps<{ workspace: Workspace }>()

const views = [
  { view: 'left', label: '왼쪽' },
  { view: 'right', label: '오른쪽' },
  { view: 'back', label: '위쪽' },
  { view: 'front', label: '아래쪽' },
  { view: 'top', label: '상공' },
] as const
</script>

<template>
  <section aria-labelledby="preview-title">
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <p class="text-sm font-semibold text-evergreen">작업 중인 워크스페이스</p>
        <h1 id="preview-title" class="mt-1 text-black-h1">{{ workspace.name }}</h1>
        <p class="mt-1 text-gray700-psm">
          방 {{ workspace.rooms.length }}개 · 가구 {{ workspace.furniture.length }}개 ·
          {{ formatUpdatedAt(workspace.updatedAt) }} 수정
        </p>
      </div>
      <RouterLink :to="`/work-spaces/${workspace.id}`" class="btn btn-lg btn-evergreen-primary">
        이어서 작업하기
      </RouterLink>
    </div>

    <div class="mt-6 grid gap-4 md:h-[600px] md:grid-cols-[200px_minmax(0,1fr)]">
      <ul
        class="grid grid-cols-3 gap-2 max-md:order-2 sm:grid-cols-5 md:grid-cols-1 md:grid-rows-5"
      >
        <li
          v-for="item in views"
          :key="item.view"
          class="relative min-h-24 overflow-hidden rounded-input border border-gray200 bg-white md:min-h-0"
        >
          <WorkspaceSnapshot
            :workspace="workspace"
            :view="item.view"
            :label="`${workspace.name} ${item.label}에서 본 모습`"
          />
          <span
            class="absolute top-1.5 left-1.5 rounded-button bg-white/90 px-1.5 py-0.5 text-xs font-medium text-gray700"
            aria-hidden="true"
          >
            {{ item.label }}
          </span>
        </li>
      </ul>
      <div class="card-white-base h-80 overflow-hidden md:h-full">
        <WorkspaceSnapshot
          :workspace="workspace"
          view="diagonal"
          :label="`${workspace.name} 대각선에서 본 모습`"
        />
      </div>
    </div>
  </section>
</template>
