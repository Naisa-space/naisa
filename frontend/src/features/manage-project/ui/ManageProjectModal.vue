<script setup lang="ts">
import { UiAlert, UiButton, UiDateField, UiModal, UiTextField } from '@naisa/ui'
import { ref } from 'vue'

import type { Project } from '@/entities/project'
import { ApiClientError } from '@/shared/api'

import { deleteProject, updateProject } from '../api/manageProject'

const props = defineProps<{ project: Project; action: 'edit' | 'remove' }>()
const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ changed: [] }>()
const name = ref(props.project.name)
const moveDate = ref(props.project.moveDate ?? '')
const address = ref(props.project.address ?? '')
const errorMessage = ref('')
const busy = ref(false)

async function submit(): Promise<void> {
  if (busy.value) return
  if (props.action === 'edit' && (!name.value.trim() || name.value.trim().length > 100 || address.value.trim().length > 255)) {
    errorMessage.value = '이름(1~100자)과 주소(최대 255자)를 확인해 주세요.'
    return
  }
  errorMessage.value = ''
  busy.value = true
  try {
    if (props.action === 'edit') {
      await updateProject(props.project.id, { name: name.value.trim(), moveDate: moveDate.value || null, address: address.value.trim() || null })
    } else {
      await deleteProject(props.project.id)
    }
    open.value = false
    emit('changed')
  } catch (error) {
    errorMessage.value = error instanceof ApiClientError
      ? error.message : '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <UiModal v-model:open="open" :title="action === 'edit' ? '프로젝트 수정' : '프로젝트 삭제'">
    <form v-if="action === 'edit'" id="project-edit-form" class="grid gap-4" novalidate @submit.prevent="submit">
      <UiTextField v-model="name" label="프로젝트 이름" maxlength="100" required />
      <UiDateField v-model="moveDate" label="이사 예정일 (선택)" />
      <UiTextField v-model="address" label="주소 (선택)" maxlength="255" />
    </form>
    <p v-else class="text-gray700-sub">
      ‘{{ project.name }}’ 프로젝트를 목록에서 삭제할까요? 이 작업은 되돌릴 수 없어요.
    </p>
    <UiAlert v-if="errorMessage" variant="danger" class="mt-4">{{ errorMessage }}</UiAlert>
    <template #actions>
      <UiButton variant="ghost" :disabled="busy" @click="open = false">취소</UiButton>
      <UiButton
        :variant="action === 'remove' ? 'danger' : 'primary'"
        :loading="busy"
        :loading-text="action === 'remove' ? '삭제 중…' : '저장 중…'"
        @click="submit"
      >{{ action === 'remove' ? '삭제하기' : '저장하기' }}</UiButton>
    </template>
  </UiModal>
</template>
