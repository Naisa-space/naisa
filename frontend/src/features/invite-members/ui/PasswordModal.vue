<script setup lang="ts">
import { UiButton, UiModal, UiTextField } from '@naisa/ui'
import { ref, useId, watch } from 'vue'

/** 초대 링크에 걸 4자리 비밀번호를 받는다. */
const { title } = defineProps<{ title: string }>()
const emit = defineEmits<{ confirm: [password: string] }>()
const open = defineModel<boolean>('open', { required: true })

const formId = useId()
const password = ref('')
const error = ref('')

watch(open, (opened) => {
  if (!opened) return
  password.value = ''
  error.value = ''
})

function submit() {
  if (!/^\d{4}$/.test(password.value)) {
    error.value = '숫자 4자리를 입력해 주세요.'
    return
  }
  emit('confirm', password.value)
}
</script>

<template>
  <UiModal v-model:open="open" :title="title">
    <p class="text-gray700-psm">링크를 받은 사람은 이 비밀번호를 입력해야 들어올 수 있어요.</p>
    <form :id="formId" class="mt-4" novalidate @submit.prevent="submit">
      <UiTextField
        v-model="password"
        label="비밀번호"
        inputmode="numeric"
        autocomplete="off"
        maxlength="4"
        :error="error"
        hint="함께 작업할 사람에게 링크와 따로 알려 주세요."
        autofocus
        @input="error = ''"
      />
    </form>
    <template #actions>
      <UiButton variant="ghost" @click="open = false">취소</UiButton>
      <UiButton type="submit" :form="formId">정하기</UiButton>
    </template>
  </UiModal>
</template>
