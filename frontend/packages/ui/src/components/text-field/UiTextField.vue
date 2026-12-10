<script setup lang="ts">
import { useId } from 'vue'

defineOptions({ inheritAttrs: false })
defineProps<{ label: string; error?: string; hint?: string }>()
const model = defineModel<string | number>()
const id = useId()
</script>

<template>
  <div class="flex min-w-0 flex-col gap-1">
    <label :for="id" class="text-gray700-label">{{ label }}</label>
    <input
      :id="id"
      v-model="model"
      v-bind="$attrs"
      class="input-white-base"
      :aria-invalid="!!error"
      :aria-describedby="error || hint ? `${id}-message` : undefined"
    />
    <p v-if="error" :id="`${id}-message`" class="text-xs text-red600-error">{{ error }}</p>
    <p v-else-if="hint" :id="`${id}-message`" class="text-gray500-small">{{ hint }}</p>
  </div>
</template>
