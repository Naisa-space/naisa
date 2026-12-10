<script setup lang="ts">
import type { BadgeVariant } from './types'

const { variant = 'neutral' } = defineProps<{ variant?: BadgeVariant }>()

const variantClass: Record<BadgeVariant, string> = {
  owned: 'badge-darkivy-owned',
  planned: 'badge-beechnut-planned',
  disposal: 'badge-tea-disposal',
  confirmed: 'badge-pesto-confirmed',
  role: 'badge-green50-role',
  neutral: 'badge-gray200-neutral',
  danger: 'badge-red50-danger',
}
</script>

<template>
  <span class="badge" :class="variantClass[variant]"><slot /></span>
</template>
