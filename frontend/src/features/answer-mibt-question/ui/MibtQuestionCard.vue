<script setup lang="ts">
import type { MibtQuestion } from '@/entities/mibt'

defineProps<{
  question: MibtQuestion
  modelValue?: string
  disabled?: boolean
}>()

const emit = defineEmits<{
  'update:modelValue': [optionId: string]
}>()
</script>

<template>
  <fieldset :disabled="disabled" class="min-w-0">
    <legend class="text-black-h2 w-full">{{ question.text }}</legend>
    <div class="mt-6 grid gap-4" :class="question.displayMode === 'IMAGE' ? 'sm:grid-cols-2' : ''">
      <label
        v-for="option in question.options"
        :key="option.id"
        class="group relative cursor-pointer overflow-hidden rounded-card border-2 bg-white transition"
        :class="modelValue === option.id
          ? 'border-evergreen shadow-card'
          : 'border-gray200 hover:border-greenlily'"
      >
        <input
          type="radio"
          :name="question.id"
          :value="option.id"
          :checked="modelValue === option.id"
          class="peer absolute left-3 top-3 size-5 accent-evergreen"
          @change="emit('update:modelValue', option.id)"
        />
        <img
          v-if="option.imageUrl"
          :src="option.imageUrl"
          :alt="`${question.text}: ${option.imageAlt ?? option.label}`"
          width="640"
          height="400"
          class="aspect-[8/5] w-full bg-gray100 object-cover"
        />
        <span class="block p-4 pl-10 text-gray700-psm peer-focus-visible:outline peer-focus-visible:outline-2 peer-focus-visible:outline-evergreen peer-focus-visible:-outline-offset-2">
          <strong class="mr-2 text-evergreen">{{ String.fromCharCode(64 + option.displayOrder) }}</strong>
          {{ option.label }}
        </span>
      </label>
    </div>
  </fieldset>
</template>
