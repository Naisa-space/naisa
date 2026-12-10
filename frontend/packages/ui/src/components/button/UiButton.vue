<script setup lang="ts">
import { LoaderCircle } from '@lucide/vue'
import { computed } from 'vue'

import type { ButtonSize, ButtonVariant } from './types'

const {
  variant = 'primary',
  size = 'md',
  type = 'button',
  loading = false,
  loadingText = '처리 중…',
  disabled = false,
} = defineProps<{
  variant?: ButtonVariant
  size?: ButtonSize
  type?: 'button' | 'submit'
  /** 처리 중에는 문구를 바꾸고 다시 누를 수 없게 한다. */
  loading?: boolean
  loadingText?: string
  disabled?: boolean
}>()

const variantClass: Record<ButtonVariant, string> = {
  primary: 'btn-evergreen-primary',
  secondary: 'btn-green50-secondary',
  outline: 'btn-white-outline',
  ghost: 'btn-gray700-ghost',
  accent: 'btn-pesto-accent',
  dangerline: 'btn-red600-dangerline',
  danger: 'btn-red600-danger',
}
const sizeClass: Record<ButtonSize, string> = { lg: 'btn-lg', md: 'btn-md', sm: 'btn-sm' }

const classes = computed(() => ['btn', sizeClass[size], variantClass[variant]])
</script>

<template>
  <button :type="type" :class="classes" :disabled="disabled || loading" :aria-busy="loading">
    <template v-if="loading">
      <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
      {{ loadingText }}
    </template>
    <slot v-else />
  </button>
</template>
