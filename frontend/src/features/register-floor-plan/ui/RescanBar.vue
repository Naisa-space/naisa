<script setup lang="ts">
import { Sparkles } from '@lucide/vue'
import { UiButton, UiTextField } from '@naisa/ui'
import { computed } from 'vue'

/** AI 결과가 마음에 들지 않을 때 다시 인식한다. 알려 줄 점을 한 줄 덧붙이면 AI가 참고한다. */
const MAX_HINT = 100

defineEmits<{ rescan: [] }>()
const hint = defineModel<string>('hint', { required: true })
const error = computed(() =>
  [...hint.value.trim()].length > MAX_HINT ? `${MAX_HINT}자 이하로 적어 주세요` : undefined,
)
</script>

<template>
  <div class="flex flex-wrap items-end gap-2 rounded-input bg-gray100 p-3">
    <UiTextField
      v-model="hint"
      class="grow"
      label="다시 인식할 때 알려 줄 점(선택)"
      placeholder="예: 욕실이 두 개예요, 발코니는 빼 주세요"
      :maxlength="MAX_HINT"
      :error="error"
      hint="지금 고친 방·문·창은 새 결과로 바뀌어요."
    />
    <UiButton variant="secondary" :disabled="!!error" @click="$emit('rescan')">
      <Sparkles class="size-4" aria-hidden="true" />
      AI로 다시 인식
    </UiButton>
  </div>
</template>
