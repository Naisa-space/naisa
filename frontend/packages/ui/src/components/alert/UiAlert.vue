<script setup lang="ts">
import { CircleAlert, CircleCheck, Info, TriangleAlert } from '@lucide/vue'

import type { AlertVariant } from './types'

const { variant = 'info' } = defineProps<{ variant?: AlertVariant }>()

const styles = {
  success: { class: 'alert-mint50-success', icon: CircleCheck },
  warning: { class: 'alert-orange50-warning', icon: TriangleAlert },
  danger: { class: 'alert-red50-danger', icon: CircleAlert },
  info: { class: 'alert-blue50-info', icon: Info },
} as const satisfies Record<AlertVariant, unknown>
</script>

<template>
  <div
    class="alert"
    :class="styles[variant].class"
    :role="variant === 'danger' ? 'alert' : 'status'"
  >
    <component :is="styles[variant].icon" class="mt-0.5 size-4 shrink-0" aria-hidden="true" />
    <div class="min-w-0 flex-1"><slot /></div>
    <slot name="action" />
  </div>
</template>
