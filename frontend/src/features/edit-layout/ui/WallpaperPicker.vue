<script setup lang="ts">
import { Check } from '@lucide/vue'

import { type Wallpaper, WALLPAPERS } from '@/entities/workspace'

const model = defineModel<Wallpaper>({ required: true })
</script>

<template>
  <div role="group" aria-label="벽지 색" class="grid grid-cols-4 gap-2">
    <button
      v-for="wallpaper in WALLPAPERS"
      :key="wallpaper.id"
      type="button"
      :aria-pressed="model === wallpaper.id"
      class="flex flex-col items-center gap-1 rounded-input border border-gray200 p-2 text-xs text-gray700 hover:border-oilgreen aria-pressed:border-evergreen aria-pressed:font-bold aria-pressed:text-evergreen"
      @click="model = wallpaper.id"
    >
      <span
        class="flex h-8 w-full items-center justify-center rounded-button border border-gray300"
        :style="{ backgroundColor: `var(--color-${wallpaper.token})` }"
      >
        <Check v-if="model === wallpaper.id" class="size-4 text-evergreen" aria-hidden="true" />
      </span>
      {{ wallpaper.label }}
    </button>
  </div>
</template>
