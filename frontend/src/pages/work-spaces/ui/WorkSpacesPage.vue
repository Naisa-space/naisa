<script setup lang="ts">
import { Plus, Trash2 } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiModal, UiSkeleton } from '@naisa/ui'
import characterPlan from '@naisa/ui/assets/character-plan.webp'
import { computed, ref } from 'vue'

import { ProjectCard, useProjectStore, type Project } from '@/entities/project'
import {
  coverPage,
  formatUpdatedAt,
  isSharedId,
  useWorkspaceStore,
  type Workspace,
  WorkspaceSnapshot,
} from '@/entities/workspace'
import { CreateProjectForm } from '@/features/create-project'
import { ManageProjectModal } from '@/features/manage-project'

const projects = useProjectStore()
void projects.load(0)
const selected = ref<Project | null>(null)
const action = ref<'edit' | 'remove'>('edit')
const managing = ref(false)
const creating = ref(false)

/** 오늘부터 이사 예정일까지 남은 날. 지난 날짜면 음수다. */
function daysUntil(date: string) {
  const [year, month, day] = date.split('-').map(Number)
  const target = new Date(year!, month! - 1, day!)
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  return Math.round((target.getTime() - today.getTime()) / 86_400_000)
}
/** 머리의 숫자 칸. 지금 불러온 프로젝트로 센다(전체 수만 서버 합계). */
const stats = computed(() => {
  const items = projects.items
  return [
    { label: '프로젝트', value: String(projects.totalElements) },
    { label: '소유', value: String(items.filter(({ role }) => role === 'OWNER').length) },
    { label: '참여', value: String(items.filter(({ role }) => role !== 'OWNER').length) },
  ]
})
/** 가장 최근(가장 늦은) 이사 예정일을 가진 프로젝트. 날짜가 없으면 없다. */
const recentMove = computed(() => {
  const latest = projects.items
    .filter((project): project is Project & { moveDate: string } => !!project.moveDate)
    .sort((a, b) => b.moveDate.localeCompare(a.moveDate))[0]
  if (!latest) return undefined
  const [, month, day] = latest.moveDate.split('-').map(Number)
  return { name: latest.name, date: latest.moveDate, month: String(month), day: String(day) }
})

function manage(project: Project, nextAction: 'edit' | 'remove'): void {
  selected.value = project
  action.value = nextAction
  managing.value = true
}

/** 공동 편집 전에 이 브라우저에만 저장한 작업. 열어서 서버 프로젝트로 옮길 수 있다. */
const library = useWorkspaceStore()
void library.load()
const localWorkspaces = computed(() => library.sorted.filter(({ id }) => !isSharedId(id)))
const target = ref<Workspace>()
const confirming = ref(false)
const removeFailed = ref(false)

function askRemove(workspace: Workspace) {
  target.value = workspace
  removeFailed.value = false
  confirming.value = true
}
async function removeLocal() {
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
  <section aria-labelledby="dashboard-title">
    <header class="dashboard-head">
      <div class="flex items-center justify-center gap-2">
        <UiBadge variant="role">프로젝트 대시보드</UiBadge>
        <span class="text-gray500-small">나의 이사 준비</span>
      </div>
      <h1 id="dashboard-title" class="dashboard-title">내 프로젝트</h1>
      <p class="text-gray700-sub">내가 소유하거나 참여한 프로젝트를 확인하고 워크스페이스로 이동하세요.</p>
      <!-- 왼쪽은 프로젝트 수, 오른쪽은 떨어진 표로 가장 최근 이사 날짜 -->
      <div v-if="projects.status === 'ready'" class="stats-row">
        <dl class="stats">
          <div v-for="stat in stats" :key="stat.label" class="stat">
            <dt>{{ stat.label }}</dt>
            <dd>{{ stat.value }}</dd>
          </div>
        </dl>
        <section
          class="stats recent"
          aria-labelledby="recent-move-title"
          :title="recentMove ? `${recentMove.name} · ${recentMove.date}` : undefined"
        >
          <h2 id="recent-move-title" class="recent-tag">Recent Move</h2>
          <dl class="contents">
            <div class="stat">
              <dt>Month</dt>
              <dd>{{ recentMove?.month ?? '—' }}</dd>
            </div>
            <div class="stat">
              <dt>Day</dt>
              <dd>{{ recentMove?.day ?? '—' }}</dd>
            </div>
          </dl>
        </section>
      </div>
      <UiButton size="lg" class="mt-2" @click="creating = true">
        <Plus class="size-5" aria-hidden="true" /> 새 워크스페이스
      </UiButton>
    </header>

    <CreateProjectForm v-model:open="creating" @created="projects.load(0)" />

    <div v-if="projects.status === 'loading'" class="mt-12 grid gap-4 sm:grid-cols-2 lg:grid-cols-3" role="status" aria-label="프로젝트를 불러오는 중">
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
    <ul v-else-if="projects.status === 'ready'" class="mt-12 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
      <ProjectCard
        v-for="project in projects.items" :key="project.id" :project="project"
        :days-left="project.moveDate ? daysUntil(project.moveDate) : undefined"
        @edit="manage($event, 'edit')" @remove="manage($event, 'remove')"
      />
      <li>
        <button type="button" class="new-card" @click="creating = true">
          <span class="new-plus"><Plus class="size-6" aria-hidden="true" /></span>
          새 프로젝트 만들기
          <span class="text-gray500-small">평면도를 넣고 새집 배치를 시작해요</span>
        </button>
      </li>
    </ul>
    <nav v-if="projects.status === 'ready' && projects.totalPages > 1" class="mt-6 flex items-center justify-center gap-3" aria-label="프로젝트 페이지">
      <UiButton variant="outline" :disabled="projects.page === 0" @click="projects.load(projects.page - 1)">이전</UiButton>
      <span class="text-gray700-psm">{{ projects.page + 1 }} / {{ projects.totalPages }}</span>
      <UiButton variant="outline" :disabled="projects.page + 1 >= projects.totalPages" @click="projects.load(projects.page + 1)">다음</UiButton>
    </nav>
    <section v-if="localWorkspaces.length || library.status === 'error'" aria-labelledby="local-title" class="mt-10">
      <h2 id="local-title" class="text-black-h2">이 브라우저에만 저장된 작업</h2>
      <p class="mt-2 text-gray700-sub">
        열어서 <strong>함께 작업</strong>을 누르면 서버 프로젝트로 옮겨 다른 기기와 사람과 이어서 할
        수 있어요.
      </p>
      <UiAlert v-if="library.status === 'error'" variant="danger" class="mt-4">
        이 브라우저에 저장된 작업을 불러오지 못했어요.
        <template #action>
          <UiButton size="sm" variant="dangerline" @click="library.load()">다시 시도</UiButton>
        </template>
      </UiAlert>
      <ul v-if="localWorkspaces.length" class="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <li
          v-for="workspace in localWorkspaces"
          :key="workspace.id"
          class="card-white-base relative overflow-hidden transition-colors"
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
              <h3 class="truncate text-black-h3">
                <RouterLink
                  :to="`/work-spaces/${workspace.id}`"
                  class="after:absolute after:inset-0"
                >
                  {{ workspace.name }}
                </RouterLink>
              </h3>
              <p class="mt-1 text-gray500-small">
                페이지 {{ workspace.pages.length }}개 ·
                {{ formatUpdatedAt(workspace.updatedAt) }} 수정
              </p>
            </div>
            <button
              type="button"
              :aria-label="`${workspace.name} 삭제`"
              class="relative z-10 flex size-9 items-center justify-center rounded-button text-gray500"
              @click="askRemove(workspace)"
            >
              <Trash2 class="size-4" aria-hidden="true" />
            </button>
          </div>
        </li>
      </ul>
    </section>
    <UiModal v-model:open="confirming" title="이 브라우저의 작업을 삭제할까요?">
      <p class="text-gray700-sub">
        ‘{{ target?.name }}’의 모든 페이지와 버전 기록이 사라지고 되돌릴 수 없어요.
      </p>
      <UiAlert v-if="removeFailed" variant="danger" class="mt-4">
        삭제하지 못했어요. 잠시 후 다시 시도해 주세요.
      </UiAlert>
      <template #actions>
        <UiButton variant="ghost" @click="confirming = false">취소</UiButton>
        <UiButton variant="danger" @click="removeLocal">삭제하기</UiButton>
      </template>
    </UiModal>
    <ManageProjectModal
      v-if="selected && managing" :key="`${selected.id}-${action}`" v-model:open="managing"
      :project="selected" :action="action" @changed="projects.load(projects.page)"
    />
  </section>
</template>

<style scoped>
.dashboard-head {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
  text-align: center;
}
.dashboard-title {
  font-family: 'Wanted Sans Variable', 'Wanted Sans', 'Pretendard Variable', Pretendard, sans-serif;
  font-size: clamp(44px, 7vw, 88px);
  font-weight: 800;
  line-height: 1.05;
  letter-spacing: -0.04em;
  color: var(--color-black);
}
.stats-row {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 16px;
  margin-top: 16px;
}
/* 칸을 나눈 숫자 표. 위는 이름, 아래는 큰 숫자. */
.stats {
  display: grid;
  grid-template-columns: repeat(3, 80px);
  overflow: hidden;
  border: 1px solid var(--color-black);
  border-radius: 12px;
  background: var(--color-white);
}
/* 최근 이사 표: 위 테두리에 이름표를 걸친다. */
.recent {
  position: relative;
  grid-template-columns: repeat(2, 80px);
  overflow: visible;
  /* 왼쪽 표와 구분되게 아주 옅은 초록만 섞는다. */
  background: color-mix(in srgb, var(--color-green50) 40%, var(--color-white));
}
.recent-tag {
  position: absolute;
  top: 0;
  left: 50%;
  translate: -50% -50%;
  border-radius: 999px;
  background: var(--color-evergreen);
  padding: 2px 10px;
  font-size: 11px;
  font-weight: 800;
  white-space: nowrap;
  color: var(--color-white);
}
.recent .stat dt {
  padding-top: 14px;
}
.stat + .stat {
  border-left: 1px solid var(--color-black);
}
.stat dt {
  padding: 10px 18px;
  border-bottom: 1px solid var(--color-black);
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
}
.stat dd {
  padding: 14px 18px;
  font-size: 26px;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.new-card {
  display: flex;
  height: 100%;
  min-height: 260px;
  width: 100%;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border: 2px dashed var(--color-gray300);
  border-radius: 20px;
  font-weight: 700;
  color: var(--color-evergreen);
  transition:
    border-color 0.2s ease,
    background 0.2s ease;
}
.new-card:hover {
  border-color: var(--color-evergreen);
  background: var(--color-green50);
}
.new-plus {
  display: flex;
  width: 48px;
  height: 48px;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--color-green50);
}
@media (max-width: 640px) {
  .stats {
    grid-template-columns: repeat(3, minmax(0, 72px));
  }
  .recent {
    grid-template-columns: repeat(2, minmax(0, 72px));
  }
}
</style>
