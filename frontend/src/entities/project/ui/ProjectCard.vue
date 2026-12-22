<script setup lang="ts">
import { ArrowRight, CalendarDays, MapPin, Pencil, Trash2, UsersRound } from '@lucide/vue'
import { UiBadge } from '@naisa/ui'
import { computed } from 'vue'

import { PROJECT_ROLE_LABEL, type Project } from '../model/types'

const { project, daysLeft } = defineProps<{
  project: Project
  /** 이사 예정일까지 남은 날. 없으면 표시하지 않는다. */
  daysLeft?: number
}>()
defineEmits<{ edit: [project: Project]; remove: [project: Project] }>()

const dday = computed(() => {
  if (daysLeft === undefined) return undefined
  if (daysLeft === 0) return 'D-DAY'
  return daysLeft > 0 ? `D-${daysLeft}` : '이사 완료'
})
</script>

<template>
  <li class="card-white-base group relative flex flex-col overflow-hidden transition-transform hover:-translate-y-1">
    <!-- 머리는 창문처럼: 얇은 창틀 안에 옅은 창살과 비스듬한 빛, 아래에 창턱 -->
    <div class="window">
      <div class="window-pane flex items-start justify-between gap-4 px-5 pt-5 pb-7">
      <div class="relative min-w-0">
        <div class="flex items-center gap-2">
          <UiBadge variant="role">{{ PROJECT_ROLE_LABEL[project.role] }}</UiBadge>
          <span class="text-gray500-small">#{{ project.id }}</span>
        </div>
        <h2 class="mt-4 truncate text-black-h2">{{ project.name }}</h2>
      </div>
      <span
        v-if="dday"
        class="relative shrink-0 rounded-full px-3 py-1 text-sm font-extrabold"
        :class="daysLeft! >= 0 ? 'bg-evergreen text-white' : 'bg-gray200 text-gray700'"
      >
        {{ dday }}
      </span>
      </div>
      <div class="window-sill" aria-hidden="true" />
    </div>
    <div class="flex flex-1 flex-col gap-3 p-6 pt-4">
      <p v-if="project.moveDate" class="flex items-center gap-2 text-gray700-psm">
        <CalendarDays class="size-4" aria-hidden="true" />
        이사 예정일 {{ project.moveDate }}
      </p>
      <p v-if="project.address" class="flex items-center gap-2 text-gray700-psm">
        <MapPin class="size-4" aria-hidden="true" />
        {{ project.address }}
      </p>
      <p class="flex items-center gap-2 text-gray700-psm">
        <UsersRound class="size-4" aria-hidden="true" />
        {{ project.owner.displayName }} · 참여자 {{ project.participantCount }}명
      </p>
      <div class="mt-auto flex items-center gap-2 pt-4">
        <RouterLink
          :to="`/work-spaces/${project.workspaceId}`"
          class="btn btn-md btn-evergreen-primary flex-1 gap-2"
        >
          워크스페이스 열기 <ArrowRight class="size-4" aria-hidden="true" />
        </RouterLink>
        <template v-if="project.role === 'OWNER'">
          <button
            type="button"
            class="btn btn-md btn-white-outline w-11 px-0"
            :aria-label="`${project.name} 수정`"
            @click="$emit('edit', project)"
          >
            <Pencil class="size-4" aria-hidden="true" />
          </button>
          <button
            type="button"
            class="btn btn-md btn-red600-dangerline w-11 px-0"
            :aria-label="`${project.name} 삭제`"
            @click="$emit('remove', project)"
          >
            <Trash2 class="size-4" aria-hidden="true" />
          </button>
        </template>
      </div>
    </div>
  </li>
</template>

<style scoped>
.window {
  padding: 12px 12px 0;
}
/* 유리창: 연한 초록 바탕에 얇은 창틀, 가운데 십자 창살은 아주 옅게 둔다. */
.window-pane {
  position: relative;
  overflow: hidden;
  border: 3px solid var(--color-white);
  border-radius: 14px 14px 6px 6px;
  outline: 1px solid var(--color-gray200);
  background:
    linear-gradient(to right, transparent calc(50% - 1px), rgb(255 255 255 / 0.7) calc(50% - 1px),
      rgb(255 255 255 / 0.7) calc(50% + 1px), transparent calc(50% + 1px)),
    linear-gradient(to bottom, transparent calc(58% - 1px), rgb(255 255 255 / 0.7) calc(58% - 1px),
      rgb(255 255 255 / 0.7) calc(58% + 1px), transparent calc(58% + 1px)),
    var(--color-green50);
}
/* 글자와 배지는 빛줄기 위에 둔다. */
.window-pane > * {
  position: relative;
  z-index: 1;
}
/* 비스듬히 들어오는 빛 한 줄기. 올리면 살짝 지나간다. */
.window-pane::after {
  content: '';
  position: absolute;
  inset: -40% auto -40% 12%;
  width: 18%;
  background: linear-gradient(90deg, transparent, rgb(255 255 255 / 0.45), transparent);
  transform: rotate(24deg);
  transition: translate 0.6s ease;
  pointer-events: none;
}
li:hover .window-pane::after {
  translate: 220% 0;
}
.window-sill {
  height: 6px;
  margin: 0 -4px;
  border-radius: 0 0 4px 4px;
  background: var(--color-gray200);
}
@media (prefers-reduced-motion: reduce) {
  .window-pane::after {
    transition: none;
  }
}
</style>
