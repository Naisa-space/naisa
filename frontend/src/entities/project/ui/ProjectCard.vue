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
    <div class="flex items-start justify-between gap-4 bg-green50 px-6 pt-6 pb-8">
      <div class="min-w-0">
        <div class="flex items-center gap-2">
          <UiBadge variant="role">{{ PROJECT_ROLE_LABEL[project.role] }}</UiBadge>
          <span class="text-gray500-small">#{{ project.id }}</span>
        </div>
        <h2 class="mt-4 truncate text-black-h2">{{ project.name }}</h2>
      </div>
      <span
        v-if="dday"
        class="shrink-0 rounded-full px-3 py-1 text-sm font-extrabold"
        :class="daysLeft! >= 0 ? 'bg-evergreen text-white' : 'bg-gray200 text-gray700'"
      >
        {{ dday }}
      </span>
    </div>
    <div class="flex flex-1 flex-col gap-3 p-6">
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
