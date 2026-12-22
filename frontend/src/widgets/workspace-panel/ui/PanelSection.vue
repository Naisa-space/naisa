<script setup lang="ts">
import { ChevronDown } from '@lucide/vue'
import { ref, useId } from 'vue'

/**
 * 작업 패널 안의 접고 펴는 구역. 제목 옆에 개수를 보이고, 오른쪽에 구역 버튼(#action)을 둘 수 있다.
 * 접어도 내용은 지우지 않고 숨기기만 한다(입력 중인 값 유지).
 */
const { title, count, defaultOpen = true } = defineProps<{
  title: string
  count?: number
  defaultOpen?: boolean
}>()
const open = ref(defaultOpen)
const id = useId()
</script>

<template>
  <section class="panel-section" :aria-labelledby="`${id}-title`">
    <div class="flex items-center gap-2">
      <button
        :id="`${id}-title`"
        type="button"
        class="flex min-w-0 flex-1 items-center gap-2 rounded-button py-1 text-left -outline-offset-2"
        :aria-expanded="open"
        :aria-controls="`${id}-body`"
        @click="open = !open"
      >
        <h3 class="truncate text-black-h4">{{ title }}</h3>
        <span
          v-if="count !== undefined"
          class="rounded-full bg-gray100 px-2 py-0.5 text-xs font-bold text-gray700 tabular-nums"
        >
          {{ count }}
        </span>
        <ChevronDown
          class="ml-auto size-4 shrink-0 text-gray500 transition-transform motion-reduce:transition-none"
          :class="open ? '' : '-rotate-90'"
          aria-hidden="true"
        />
      </button>
      <slot name="action" />
    </div>
    <div v-show="open" :id="`${id}-body`" class="mt-3">
      <slot />
    </div>
  </section>
</template>

<style scoped>
.panel-section + .panel-section {
  margin-top: 20px;
  border-top: 1px solid var(--color-gray200);
  padding-top: 20px;
}
</style>
