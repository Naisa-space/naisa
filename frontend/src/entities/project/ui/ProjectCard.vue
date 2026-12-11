<script setup lang="ts">
import { CalendarDays, UsersRound } from '@lucide/vue'
import { UiBadge, UiButton } from '@naisa/ui'

import { PROJECT_ROLE_LABEL, type Project } from '../model/types'

defineProps<{ project: Project }>()
defineEmits<{ edit: [project: Project]; remove: [project: Project] }>()
</script>

<template>
  <li class="card-white-base flex flex-col overflow-hidden">
    <div class="flex min-h-30 items-start justify-between gap-4 bg-green50 p-5">
      <div class="min-w-0">
        <UiBadge variant="role">{{ PROJECT_ROLE_LABEL[project.role] }}</UiBadge>
        <h2 class="mt-3 truncate text-black-h3">{{ project.name }}</h2>
      </div>
      <span class="text-gray500-small">#{{ project.id }}</span>
    </div>
    <div class="flex flex-1 flex-col gap-3 p-5">
      <p v-if="project.moveDate" class="flex items-center gap-2 text-gray700-psm">
        <CalendarDays class="size-4" aria-hidden="true" />
        이사 예정일 {{ project.moveDate }}
      </p>
      <p v-if="project.address" class="text-gray700-psm">{{ project.address }}</p>
      <p class="flex items-center gap-2 text-gray700-psm">
        <UsersRound class="size-4" aria-hidden="true" />
        {{ project.owner.displayName }} · 참여자 {{ project.participantCount }}명
      </p>
      <div class="mt-auto flex flex-wrap items-center gap-2 pt-4">
        <RouterLink :to="`/work-spaces/${project.workspaceId}`" class="btn btn-md btn-evergreen-primary">
          워크스페이스 열기
        </RouterLink>
        <template v-if="project.role === 'OWNER'">
          <UiButton size="sm" variant="outline" @click="$emit('edit', project)">수정</UiButton>
          <UiButton size="sm" variant="dangerline" @click="$emit('remove', project)">삭제</UiButton>
        </template>
      </div>
    </div>
  </li>
</template>
