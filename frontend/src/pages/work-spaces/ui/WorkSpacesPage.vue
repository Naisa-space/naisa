<script setup lang="ts">
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiSkeleton } from '@naisa/ui'
import characterPlan from '@naisa/ui/assets/character-plan.webp'
import { ref } from 'vue'

import { ProjectCard, useProjectStore, type Project } from '@/entities/project'
import { CreateProjectForm } from '@/features/create-project'
import { ManageProjectModal } from '@/features/manage-project'

const projects = useProjectStore()
void projects.load(0)
const selected = ref<Project | null>(null)
const action = ref<'edit' | 'remove'>('edit')
const managing = ref(false)
const creating = ref(false)

function manage(project: Project, nextAction: 'edit' | 'remove'): void {
  selected.value = project
  action.value = nextAction
  managing.value = true
}
</script>

<template>
  <section aria-labelledby="dashboard-title">
    <header class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <div class="flex items-center gap-2">
          <UiBadge variant="role">프로젝트 대시보드</UiBadge>
          <span class="text-gray500-small">나의 이사 준비</span>
        </div>
        <h1 id="dashboard-title" class="mt-3 text-black-h1">내 프로젝트</h1>
        <p class="mt-2 text-gray700-sub">
          내가 소유하거나 참여한 프로젝트를 확인하고 워크스페이스로 이동하세요.
        </p>
      </div>
      <UiButton @click="creating = true">새 워크스페이스</UiButton>
    </header>

    <CreateProjectForm v-model:open="creating" @created="projects.load(0)" />

    <div v-if="projects.status === 'loading'" class="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-3" role="status" aria-label="프로젝트를 불러오는 중">
      <UiSkeleton v-for="index in 3" :key="index" class="h-72" />
    </div>
    <UiAlert v-else-if="projects.status === 'error'" variant="danger" class="mt-6">
      프로젝트를 불러오지 못했어요. 연결 상태를 확인하고 다시 시도해 주세요.
      <template #action><UiButton size="sm" variant="dangerline" @click="projects.load()">다시 시도</UiButton></template>
    </UiAlert>
    <UiEmptyState
      v-else-if="projects.status === 'ready' && !projects.items.length"
      class="mt-6 py-20"
      :image="characterPlan"
      :image-height="160"
      title="아직 프로젝트가 없어요"
      description="첫 프로젝트를 만들고 새집 배치를 시작해 보세요."
    >
      <UiButton @click="creating = true">새 워크스페이스</UiButton>
    </UiEmptyState>
    <ul v-else-if="projects.status === 'ready'" class="mt-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
      <ProjectCard
        v-for="project in projects.items" :key="project.id" :project="project"
        @edit="manage($event, 'edit')" @remove="manage($event, 'remove')"
      />
    </ul>
    <nav v-if="projects.status === 'ready' && projects.totalPages > 1" class="mt-6 flex items-center justify-center gap-3" aria-label="프로젝트 페이지">
      <UiButton variant="outline" :disabled="projects.page === 0" @click="projects.load(projects.page - 1)">이전</UiButton>
      <span class="text-gray700-psm">{{ projects.page + 1 }} / {{ projects.totalPages }}</span>
      <UiButton variant="outline" :disabled="projects.page + 1 >= projects.totalPages" @click="projects.load(projects.page + 1)">다음</UiButton>
    </nav>
    <ManageProjectModal
      v-if="selected && managing" :key="`${selected.id}-${action}`" v-model:open="managing"
      :project="selected" :action="action" @changed="projects.load(projects.page)"
    />
  </section>
</template>
