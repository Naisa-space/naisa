<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, useId, watch } from 'vue'

import { UiAlert, UiButton, UiSegmentedControl, UiSelect, UiTextField } from '@naisa/ui'

import {
  INQUIRY_CONTENT_MAX,
  INQUIRY_EMAIL_MAX,
  INQUIRY_TITLE_MAX,
  inquiryCategoryLabels,
  validateInquiry,
} from '../lib/inquiryRules'
import type { InquiryCategory, InquiryDraft, InquiryResult } from '../model/types'

const props = defineProps<{
  /** 보내기 요청. 성공하면 sent 이벤트를 낸다. */
  submit: (draft: InquiryDraft) => Promise<InquiryResult>
  canAttach?: boolean
  workspaces?: { id: number; name: string }[]
  initialWorkspaceId?: number
  workspacesLoading?: boolean
}>()
const emit = defineEmits<{ sent: [] }>()

const categoryOptions = (Object.keys(inquiryCategoryLabels) as InquiryCategory[])
  .map((value) => ({ value, label: inquiryCategoryLabels[value] }))

const form = ref<HTMLFormElement>()
const draft = ref<InquiryDraft>({ category: 'QUESTION', title: '', content: '', email: '' })
const submitted = ref(false)
const submitting = ref(false)
const result = ref<InquiryResult | null>(null)
const contentId = useId()
const photoId = useId()
const workspaceId = useId()
const selectedWorkspace = ref('')
const photos = ref<{ file: File; url: string }[]>([])
const photoError = ref('')
watch(() => props.initialWorkspaceId, (id) => {
  selectedWorkspace.value = id ? String(id) : ''
  draft.value.workspaceId = id
}, { immediate: true })
watch(selectedWorkspace, (id) => { draft.value.workspaceId = id ? Number(id) : undefined })

function selectPhotos(event: Event): void {
  const input = event.target as HTMLInputElement
  const files = [...(input.files ?? [])]
  photoError.value = ''
  if (photos.value.length + files.length > 3 || files.some((file) =>
    !['image/jpeg', 'image/png'].includes(file.type) || file.size > 10 * 1024 * 1024 || !file.size)) {
    photoError.value = 'JPG·PNG 사진을 최대 3장, 한 장에 10MB 이하로 골라 주세요.'
  } else {
    photos.value.push(...files.map((file) => ({ file, url: URL.createObjectURL(file) })))
  }
  input.value = ''
}
function removePhoto(index: number): void {
  const [photo] = photos.value.splice(index, 1)
  if (photo) URL.revokeObjectURL(photo.url)
  photoError.value = ''
}
onBeforeUnmount(() => photos.value.forEach((photo) => URL.revokeObjectURL(photo.url)))

const errors = computed(() => (submitted.value ? validateInquiry(draft.value) : {}))

const placeholders: Record<InquiryCategory, string> = {
  QUESTION: '궁금한 점을 자유롭게 적어 주세요.',
  BUG: '어떤 화면에서 무엇을 했을 때 어떻게 되었는지 적어 주시면 빨리 고칠 수 있어요. (예: 크롬, 3D 버튼을 누르면 하얀 화면)',
  SUGGESTION: '있으면 좋겠는 기능이나 불편했던 점을 알려 주세요.',
  OTHER: '나이사 팀에게 하고 싶은 말을 적어 주세요.',
}

watch(draft, () => { if (result.value !== 'ok') result.value = null }, { deep: true })

async function onSubmit(): Promise<void> {
  if (submitting.value) return
  submitted.value = true
  if (Object.keys(validateInquiry(draft.value)).length > 0) {
    await nextTick()
    form.value?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()
    return
  }
  submitting.value = true
  result.value = null
  try {
    result.value = await props.submit({
      ...draft.value,
      ...(photos.value.length ? { photos: photos.value.map((photo) => photo.file) } : {}),
    })
    if (result.value === 'ok') emit('sent')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <form ref="form" class="space-y-5" novalidate @submit.prevent="onSubmit">
    <div class="grid gap-2">
      <span class="text-gray700-label">문의 종류</span>
      <UiSegmentedControl v-model="draft.category" label="문의 종류" :options="categoryOptions" class="flex w-full flex-wrap" />
    </div>
    <UiTextField
      v-model="draft.title"
      label="제목"
      placeholder="한 줄로 요약해 주세요"
      :maxlength="INQUIRY_TITLE_MAX"
      :error="errors.title"
    />
    <div class="grid gap-1">
      <label :for="contentId" class="text-gray700-label">내용</label>
      <textarea
        :id="contentId"
        v-model="draft.content"
        class="input-white-base min-h-44"
        :maxlength="INQUIRY_CONTENT_MAX"
        :placeholder="placeholders[draft.category]"
        :aria-invalid="!!errors.content"
        :aria-describedby="`${contentId}-message`"
      />
      <p v-if="errors.content" :id="`${contentId}-message`" class="text-xs text-red600-error">{{ errors.content }}</p>
      <p v-else :id="`${contentId}-message`" class="text-right text-gray500-small">
        {{ draft.content.length }} / {{ INQUIRY_CONTENT_MAX }}자
      </p>
    </div>
    <UiTextField
      v-model="draft.email"
      type="email"
      label="답변 받을 이메일 (선택)"
      placeholder="name@example.com"
      autocomplete="email"
      :maxlength="INQUIRY_EMAIL_MAX"
      :error="errors.email"
      hint="답변이 필요할 때만 적어 주세요. 문의 답변에만 쓰고, 처리한 뒤에는 다른 곳에 쓰지 않아요."
    />
    <template v-if="canAttach">
      <div class="grid gap-2">
        <label :for="workspaceId" class="text-gray700-label">관련 워크스페이스 (선택)</label>
        <UiSelect :id="workspaceId" v-model="selectedWorkspace" :disabled="submitting || workspacesLoading"
          :options="[{ value: '', label: workspacesLoading ? '불러오는 중…' : '선택 안 함' }, ...(workspaces ?? []).map((item) => ({ value: String(item.id), label: item.name }))]" />
        <p class="text-gray500-small">선택하면 관리자가 저장된 평면도와 가구 배치를 읽기 전용으로 확인할 수 있어요.</p>
      </div>
      <div class="grid gap-2">
        <label :for="photoId" class="text-gray700-label">사진 첨부 (선택)</label>
        <input :id="photoId" type="file" accept="image/jpeg,image/png" multiple :disabled="submitting"
          :aria-describedby="`${photoId}-hint`" @change="selectPhotos" />
        <p :id="`${photoId}-hint`" class="text-gray500-small">JPG·PNG, 최대 3장, 한 장에 10MB 이하. 작성자와 관리자만 볼 수 있어요.</p>
        <p v-if="photoError" role="alert" class="text-sm text-red600-error">{{ photoError }}</p>
        <ul v-if="photos.length" class="flex flex-wrap gap-3" aria-label="첨부 사진 미리보기">
          <li v-for="(photo, index) in photos" :key="photo.url" class="grid w-28 gap-1">
            <img :src="photo.url" :alt="`첨부 사진 ${index + 1} 미리보기`" class="h-24 w-28 rounded-card object-cover" />
            <UiButton size="sm" variant="outline" :disabled="submitting" :aria-label="`사진 ${index + 1} 제거`" @click="removePhoto(index)">제거</UiButton>
          </li>
        </ul>
      </div>
    </template>
    <p v-else class="text-gray500-small">사진과 워크스페이스는 로그인한 뒤 첨부할 수 있어요.</p>
    <UiAlert v-if="result === 'invalid-attachment'" variant="danger">
      첨부를 확인해 주세요. 사진은 JPG·PNG, 한 장에 10MB 이하이며 접근 가능한 워크스페이스만 연결할 수 있어요. 로그인 상태도 확인해 주세요.
    </UiAlert>
    <UiAlert v-else-if="result === 'limited'" variant="warning">
      문의를 짧은 시간에 너무 많이 보냈어요. 1시간 뒤에 다시 보내 주세요.
    </UiAlert>
    <UiAlert v-else-if="result === 'failed'" variant="danger">
      문의를 보내지 못했어요. 잠시 후 다시 시도해 주세요. 적은 내용은 그대로 남아 있어요.
    </UiAlert>
    <UiButton type="submit" size="lg" class="w-full" :loading="submitting" loading-text="보내는 중…">문의 보내기</UiButton>
  </form>
</template>
