<script setup lang="ts">
import { UiAlert, UiButton, UiTextField } from '@naisa/ui'
import { ref } from 'vue'

import { ApiClientError } from '@/shared/api'

import { createProject } from '../api/createProject'

const emit = defineEmits<{ created: [] }>()
const name = ref('')
const moveDate = ref('')
const nameError = ref('')
const dateError = ref('')
const errorMessage = ref('')
const submitting = ref(false)
let createKey = crypto.randomUUID()

function validate(): boolean {
  nameError.value = name.value.trim() ? '' : '프로젝트 이름을 입력해 주세요.'
  if (name.value.trim().length > 100) nameError.value = '이름은 100자 이하여야 합니다.'
  dateError.value = /^\d{4}-\d{2}-\d{2}$/.test(moveDate.value) && !Number.isNaN(Date.parse(moveDate.value))
    ? '' : '이사 예정일을 선택해 주세요.'
  return !nameError.value && !dateError.value
}

async function submit(): Promise<void> {
  if (submitting.value || !validate()) return
  submitting.value = true
  errorMessage.value = ''
  try {
    await createProject({ name: name.value.trim(), moveDate: moveDate.value, createKey })
    createKey = crypto.randomUUID()
    name.value = ''
    moveDate.value = ''
    emit('created')
  } catch (error) {
    errorMessage.value = error instanceof ApiClientError
      ? error.message : '프로젝트를 만들지 못했어요. 입력값을 유지했으니 다시 시도해 주세요.'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <form class="card-white-base grid gap-4 p-6 md:grid-cols-[minmax(0,1fr)_minmax(0,1fr)_auto] md:items-end" @submit.prevent="submit">
    <UiTextField v-model="name" label="프로젝트 이름" placeholder="예: 우리 집 이사" maxlength="100" :error="nameError" required />
    <UiTextField v-model="moveDate" label="이사 예정일" type="date" :error="dateError" required />
    <UiButton type="submit" :loading="submitting" loading-text="만드는 중…">프로젝트 만들기</UiButton>
    <UiAlert v-if="errorMessage" variant="danger" class="md:col-span-3">{{ errorMessage }}</UiAlert>
  </form>
</template>
