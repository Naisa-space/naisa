<script setup lang="ts" generic="T extends string">
defineProps<{ label: string; options: readonly { value: T; label: string }[] }>()
const model = defineModel<T>({ required: true })
</script>

<template>
  <div
    role="group"
    :aria-label="label"
    class="inline-flex gap-1 rounded-input border border-gray200 bg-white p-1"
  >
    <button
      v-for="option in options"
      :key="option.value"
      type="button"
      :aria-pressed="model === option.value"
      class="h-8 min-w-12 flex-auto rounded-button px-3 text-sm font-semibold whitespace-nowrap text-gray700 transition-colors hover:bg-gray100 aria-pressed:bg-evergreen aria-pressed:text-white"
      @click="model = option.value"
    >
      {{ option.label }}
    </button>
  </div>
</template>
