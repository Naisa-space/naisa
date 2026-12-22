<script setup lang="ts">
import { UiAlert, UiButton, UiDateField, UiModal, UiTextField } from '@naisa/ui'
import { ref } from 'vue'
import { useRouter } from 'vue-router'

import { ApiClientError } from '@/shared/api'

import { createProject } from '../api/createProject'
import { stageFloorPlan } from '../model/pendingFloorPlan'

const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ created: [] }>()
const router = useRouter()
const name = ref('')
const moveDate = ref('')
const address = ref('')
const floorPlan = ref<File>()
const nameError = ref('')
const dateError = ref('')
const addressError = ref('')
const fileError = ref('')
const errorMessage = ref('')
const submitting = ref(false)
let createKey = crypto.randomUUID()

function chooseFile(event: Event): void {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (!['image/jpeg', 'image/png'].includes(file.type)) {
    floorPlan.value = undefined
    fileError.value = 'JPG 또는 PNG 이미지만 선택할 수 있어요.'
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    floorPlan.value = undefined
    fileError.value = '평면도 이미지는 10MB 이하여야 해요.'
    return
  }
  fileError.value = ''
  floorPlan.value = file
}

function validate(): boolean {
  nameError.value = !name.value.trim() ? '워크스페이스 이름을 입력해 주세요.'
    : name.value.trim().length > 100 ? '이름은 100자 이하여야 해요.' : ''
  dateError.value = moveDate.value && !/^\d{4}-\d{2}-\d{2}$/.test(moveDate.value)
    ? '이사 예정일을 확인해 주세요.' : ''
  addressError.value = address.value.trim().length > 255 ? '주소는 255자 이하여야 해요.' : ''
  return !nameError.value && !dateError.value && !addressError.value && !fileError.value
}

async function submit(): Promise<void> {
  if (submitting.value || !validate()) return
  submitting.value = true
  errorMessage.value = ''
  try {
    const project = await createProject({
      name: name.value.trim(),
      moveDate: moveDate.value || null,
      address: address.value.trim() || null,
      createKey,
    })
    createKey = crypto.randomUUID()
    if (floorPlan.value) stageFloorPlan(String(project.workspaceId), floorPlan.value)
    emit('created')
    open.value = false
    void router.push(`/work-spaces/${project.workspaceId}`)
  } catch (error) {
    errorMessage.value = error instanceof ApiClientError
      ? error.message : '워크스페이스를 만들지 못했어요. 입력값을 유지했으니 다시 시도해 주세요.'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <UiModal v-model:open="open" title="새 프로젝트 만들기" persistent>
    <form id="project-create-form" class="grid gap-4" novalidate @submit.prevent="submit">
      <UiTextField v-model="name" label="워크스페이스 이름" placeholder="워크스페이스 이름을 입력해 주세요" maxlength="100" :error="nameError" required />
      <UiDateField v-model="moveDate" label="이사 예정일 (선택)" :error="dateError" />
      <UiTextField v-model="address" label="주소 (선택)" placeholder="주소를 입력해 주세요" maxlength="255" :error="addressError" />
      <div class="grid gap-1">
        <span class="text-gray700-label">평면도 이미지 (선택)</span>
        <label class="flex cursor-pointer items-center gap-3 rounded-input border border-gray300 p-3 text-sm has-focus-visible:outline-2 has-focus-visible:outline-evergreen">
          <input type="file" class="sr-only" accept="image/jpeg,image/png" aria-label="평면도 이미지 선택" @change="chooseFile" />
          <span class="rounded-button bg-green50 px-3 py-2 font-semibold text-evergreen">파일 선택</span>
          <span class="min-w-0 truncate">{{ floorPlan?.name ?? '선택한 파일이 없어요' }}</span>
        </label>
        <p class="text-gray500-small">JPG·PNG, 10MB 이하. 생성 후 평면도 구조를 완성할 수 있어요.</p>
        <button v-if="floorPlan || fileError" type="button" class="justify-self-start text-gray700-psm underline" @click="floorPlan = undefined; fileError = ''">선택 취소</button>
      </div>
      <UiAlert v-if="fileError" variant="danger">{{ fileError }}</UiAlert>
      <UiAlert v-if="errorMessage" variant="danger">{{ errorMessage }}</UiAlert>
    </form>
    <template #actions>
      <UiButton variant="ghost" :disabled="submitting" @click="open = false">취소</UiButton>
      <UiButton type="submit" form="project-create-form" :loading="submitting" loading-text="만드는 중…">만들고 이동하기</UiButton>
    </template>
  </UiModal>
</template>
