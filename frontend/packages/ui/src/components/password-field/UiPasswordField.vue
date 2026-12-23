<script setup lang="ts">
import { ref, useId } from 'vue'
import { Eye, EyeOff } from '@lucide/vue'

defineOptions({ inheritAttrs: false })
defineProps<{ label: string; error?: string; hint?: string }>()
const model = defineModel<string>()
const id = useId()
/** 입력한 비밀번호를 글자로 보여 줄지. 기본은 가린다. */
const visible = ref(false)
</script>

<template>
  <div class="flex min-w-0 flex-col gap-1">
    <label :for="id" class="text-gray700-label">{{ label }}</label>
    <div class="relative">
      <input
        :id="id"
        v-model="model"
        v-bind="$attrs"
        :type="visible ? 'text' : 'password'"
        class="input-white-base pr-11"
        autocapitalize="off"
        spellcheck="false"
        :aria-invalid="!!error"
        :aria-describedby="error || hint ? `${id}-message` : undefined"
      />
      <button
        type="button"
        class="absolute inset-y-0 right-0 flex w-11 items-center justify-center rounded-r-input text-gray500 transition-colors hover:text-evergreen focus-visible:text-evergreen focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-evergreen"
        :aria-label="visible ? `${label} 숨기기` : `${label} 보기`"
        :aria-pressed="visible"
        :aria-controls="id"
        @click="visible = !visible"
      >
        <EyeOff v-if="visible" class="size-5" aria-hidden="true" />
        <Eye v-else class="size-5" aria-hidden="true" />
      </button>
    </div>
    <p v-if="error" :id="`${id}-message`" class="text-xs text-red600-error">{{ error }}</p>
    <p v-else-if="hint" :id="`${id}-message`" class="text-gray500-small">{{ hint }}</p>
  </div>
</template>
