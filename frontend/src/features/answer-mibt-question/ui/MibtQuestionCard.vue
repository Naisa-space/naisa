<script setup lang="ts">
import { ref } from 'vue'
import { Check } from '@lucide/vue'
import type { MibtQuestion } from '@/entities/mibt'
import { backendUrl } from '@/shared/config'

defineProps<{
  question: MibtQuestion
  modelValue?: string
  disabled?: boolean
}>()

const emit = defineEmits<{
  'update:modelValue': [optionId: string]
}>()
const failedImages = ref<Record<string, boolean>>({})
</script>

<template>
  <fieldset :disabled="disabled" class="min-w-0">
    <legend class="text-black-h2 w-full">{{ question.text }}</legend>
    <div
      class="mt-6 grid gap-4 max-sm:gap-2"
      :class="question.displayMode === 'IMAGE' ? 'grid-cols-2' : ''"
    >
      <label
        v-for="option in question.options"
        :key="option.id"
        class="group relative cursor-pointer overflow-hidden rounded-card border-2 bg-white transition"
        :class="
          modelValue === option.id
            ? 'border-evergreen shadow-card'
            : 'border-gray200'
        "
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
          v-if="option.imageUrl && !failedImages[option.id]"
          :src="backendUrl(option.imageUrl)"
          :alt="`${question.text}: ${option.imageAlt ?? option.label}`"
          width="382"
          height="339"
          loading="lazy"
          decoding="async"
          class="aspect-[1.13] w-full bg-gray100 object-contain"
          @error="failedImages[option.id] = true"
        />
        <span
          v-else-if="option.imageUrl"
          role="img"
          :aria-label="option.imageAlt ?? option.label"
          class="grid aspect-[1.13] place-items-center bg-gray100 p-3 text-gray700-psm"
          >이미지를 불러오지 못했어요. 아래 설명으로 선택해 주세요.</span
        >
        <Check
          v-if="modelValue === option.id"
          class="absolute right-2 top-2 size-6 rounded-full bg-evergreen p-1 text-white"
          aria-hidden="true"
        />
        <span
          class="block text-gray700-psm peer-focus-visible:outline peer-focus-visible:outline-2 peer-focus-visible:outline-evergreen peer-focus-visible:-outline-offset-2"
          :class="question.displayMode === 'IMAGE' ? 'p-3 max-sm:p-2' : 'p-4 pl-10'"
        >
          <strong class="mr-2 text-evergreen">{{
            String.fromCharCode(64 + option.displayOrder)
          }}</strong>
          {{ option.label }}
        </span>
      </label>
    </div>
  </fieldset>
</template>
