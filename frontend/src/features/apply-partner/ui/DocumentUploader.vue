<script setup lang="ts">
import { Download, FileText, Trash2, Upload } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiSegmentedControl } from '@naisa/ui'
import { ref, useId, useTemplateRef } from 'vue'

import {
  deleteDocument,
  documentTypeLabels,
  downloadDocument,
  formatFileSize,
  type PartnerApplication,
  type PartnerDocument,
  type PartnerDocumentType,
  partnerErrorMessage,
  uploadDocument,
  usePartnerApplicationStore,
} from '@/entities/partner'

import { documentFileError } from '../model/businessInfoForm'

/**
 * 증빙 업로드. 진행률을 보여 주고, 실패하면 고른 파일을 남겨 다시 시도할 수 있다.
 * 업로드가 끝날 때까지 다른 업로드를 시작하지 않는다(중복 제출 방지).
 */
const props = defineProps<{ application: PartnerApplication }>()
const store = usePartnerApplicationStore()
const type = ref<PartnerDocumentType>('BUSINESS_REGISTRATION')
const pending = ref<File | null>(null)
const progress = ref<number | null>(null)
const error = ref('')
const busyId = ref<number | null>(null)
const input = useTemplateRef<HTMLInputElement>('input')
const inputId = useId()
const typeOptions = [
  { value: 'BUSINESS_REGISTRATION', label: documentTypeLabels.BUSINESS_REGISTRATION },
  { value: 'OTHER', label: documentTypeLabels.OTHER },
] as const

function choose(event: Event): void {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  error.value = documentFileError(file) ?? ''
  pending.value = error.value ? null : file
  if (pending.value) void upload()
}

async function upload(): Promise<void> {
  const file = pending.value
  if (!file || progress.value !== null) return
  progress.value = 0
  error.value = ''
  try {
    store.apply(await uploadDocument(type.value, file, (percent) => (progress.value = percent)))
    pending.value = null
    if (input.value) input.value.value = ''
  } catch (cause) {
    error.value = partnerErrorMessage(cause)
  } finally {
    progress.value = null
  }
}

async function remove(document: PartnerDocument): Promise<void> {
  if (busyId.value !== null) return
  busyId.value = document.id
  error.value = ''
  try {
    store.apply(await deleteDocument(document.id))
  } catch (cause) {
    error.value = partnerErrorMessage(cause)
  } finally {
    busyId.value = null
  }
}

async function download(document: PartnerDocument): Promise<void> {
  try {
    const url = URL.createObjectURL(await downloadDocument(document.id))
    const link = Object.assign(window.document.createElement('a'), { href: url, download: document.originalName })
    link.click()
    setTimeout(() => URL.revokeObjectURL(url), 1000)
  } catch (cause) {
    error.value = partnerErrorMessage(cause)
  }
}
</script>

<template>
  <section class="card-white-base grid gap-4 p-6" aria-labelledby="documents-title">
    <div>
      <h2 id="documents-title" class="text-black-h3">사업자 증빙</h2>
      <p class="mt-1 text-gray700-psm">
        사업자등록증은 꼭 필요해요. PDF·JPG·PNG, 10MB 이하로 5개까지 올릴 수 있고 운영팀과 본인만 볼 수 있어요.
      </p>
    </div>

    <ul v-if="props.application.documents.length > 0" class="divide-y divide-gray200 rounded-input border border-gray200">
      <li v-for="document in props.application.documents" :key="document.id" class="flex flex-wrap items-center gap-3 px-4 py-3">
        <FileText class="size-5 text-gray500" aria-hidden="true" />
        <span class="min-w-0 flex-1">
          <span class="block truncate text-black-psm">{{ document.originalName }}</span>
          <span class="text-gray500-small">{{ formatFileSize(document.sizeBytes) }}</span>
        </span>
        <UiBadge :variant="document.type === 'BUSINESS_REGISTRATION' ? 'confirmed' : 'neutral'">
          {{ documentTypeLabels[document.type] }}
        </UiBadge>
        <UiButton size="sm" variant="ghost" :aria-label="`${document.originalName} 받기`" @click="download(document)">
          <Download class="size-4" aria-hidden="true" />
        </UiButton>
        <UiButton
          v-if="props.application.editable" size="sm" variant="ghost" :aria-label="`${document.originalName} 삭제`"
          :loading="busyId === document.id" loading-text="" @click="remove(document)"
        >
          <Trash2 class="size-4" aria-hidden="true" />
        </UiButton>
      </li>
    </ul>

    <template v-if="props.application.editable">
      <UiSegmentedControl v-model="type" label="증빙 종류" :options="typeOptions" />
      <div class="flex flex-wrap items-center gap-3">
        <label
          :for="inputId"
          class="btn btn-md btn-white-outline cursor-pointer"
          :class="{ 'pointer-events-none opacity-60': progress !== null }"
        >
          <Upload class="size-4" aria-hidden="true" />
          파일 선택해 올리기
        </label>
        <input
          :id="inputId" ref="input" type="file" class="sr-only" accept="application/pdf,image/jpeg,image/png"
          aria-label="증빙 파일 선택" :disabled="progress !== null" @change="choose"
        />
        <div v-if="progress !== null" class="flex min-w-48 flex-1 items-center gap-2" role="status" aria-live="polite">
          <progress class="h-2 flex-1 accent-evergreen" max="100" :value="progress" aria-label="업로드 진행률" />
          <span class="text-gray500-small">{{ progress }}%</span>
        </div>
      </div>
      <UiAlert v-if="error" variant="danger">
        {{ error }}
        <template v-if="pending" #action>
          <UiButton size="sm" variant="dangerline" @click="upload">다시 시도</UiButton>
        </template>
      </UiAlert>
    </template>
  </section>
</template>
