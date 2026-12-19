<script setup lang="ts">
import { QUOTE_STEPS, type QuoteStep } from '../model/quoteForm'

/** 작성 단계. 아무 단계로나 이동할 수 있고, 이동할 때 지금 내용을 저장한다. */
defineProps<{ current: QuoteStep }>()
const emit = defineEmits<{ go: [step: QuoteStep] }>()
</script>

<template>
  <nav aria-label="견적 요청 작성 단계">
    <ol class="flex gap-1 overflow-x-auto">
      <li v-for="(step, index) in QUOTE_STEPS" :key="step.key">
        <button
          type="button"
          class="flex items-center gap-2 rounded-input px-3 py-2 text-sm whitespace-nowrap text-gray700 hover:bg-gray100 aria-[current=step]:bg-green50 aria-[current=step]:font-bold aria-[current=step]:text-evergreen"
          :aria-current="current === step.key ? 'step' : undefined"
          @click="emit('go', step.key)"
        >
          <span class="flex size-5 items-center justify-center rounded-full border border-current text-xs">{{ index + 1 }}</span>
          {{ step.label }}
        </button>
      </li>
    </ol>
  </nav>
</template>
