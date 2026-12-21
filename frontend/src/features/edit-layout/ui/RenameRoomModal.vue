<script setup lang="ts">
import { UiButton, UiModal, UiTextField } from '@naisa/ui'
import { ref, watch } from 'vue'

import { type Room, roomTypeHint } from '@/entities/workspace'

import { useLayoutEditorStore } from '../model/layoutEditorStore'

/** 방 이름만 바꾼다. 원래 공간 종류(방·욕실 등)는 그대로 남아 이름 옆에 흐리게 보인다. */
const props = defineProps<{ room?: Room }>()
const open = defineModel<boolean>('open', { required: true })
const editor = useLayoutEditorStore()
const name = ref('')
const error = ref('')

watch(open, (value) => {
  if (!value || !props.room) return
  name.value = props.room.name
  error.value = ''
}, { immediate: true })

function submit() {
  const next = name.value.trim()
  if (!next) {
    error.value = '방 이름을 입력해 주세요'
    return
  }
  if (props.room) editor.renameRoom(props.room.id, next)
  open.value = false
}
</script>

<template>
  <UiModal v-model:open="open" title="방 이름 바꾸기">
    <form class="flex flex-col gap-4" novalidate @submit.prevent="submit">
      <UiTextField
        v-model="name"
        label="방 이름"
        maxlength="20"
        placeholder="방 이름을 입력해 주세요"
        :error="error"
      />
      <p v-if="room" class="text-gray500-small">
        원래 공간: {{ roomTypeHint(room) }}
      </p>
      <div class="flex justify-end gap-2">
        <UiButton variant="ghost" @click="open = false">취소</UiButton>
        <UiButton type="submit">바꾸기</UiButton>
      </div>
    </form>
  </UiModal>
</template>
