<script setup lang="ts">
import type { PartnerOption } from '@/entities/partner'

import { toggleCode } from '../model/selection'

defineProps<{ legend: string; options: PartnerOption[]; disabled?: boolean }>()
const selected = defineModel<string[]>({ required: true })
</script>

<template>
  <fieldset :disabled="disabled">
    <legend class="text-gray700-label">{{ legend }}</legend>
    <div class="mt-2 flex flex-wrap gap-2">
      <label
        v-for="option in options"
        :key="option.code"
        class="flex cursor-pointer items-center gap-2 rounded-input border border-gray200 px-3 py-2 text-sm text-gray700 has-checked:border-evergreen has-checked:bg-green50 has-checked:text-evergreen"
      >
        <input
          type="checkbox"
          class="accent-evergreen"
          :value="option.code"
          :checked="selected.includes(option.code)"
          @change="selected = toggleCode(selected, option.code, options.map((item) => item.code))"
        />
        {{ option.label }}
      </label>
    </div>
  </fieldset>
</template>
