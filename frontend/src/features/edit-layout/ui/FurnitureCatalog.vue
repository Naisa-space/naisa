<script setup lang="ts">
import { type CatalogItem, FURNITURE_CATALOG, furnitureImage } from '@/entities/workspace'

const emit = defineEmits<{ add: [item: CatalogItem] }>()
</script>

<template>
  <ul class="grid grid-cols-3 gap-2">
    <li v-for="item in FURNITURE_CATALOG" :key="item.kind">
      <button
        type="button"
        :aria-label="`${item.name} 추가`"
        class="flex w-full flex-col items-center rounded-input border border-gray200 bg-white px-1 pt-2 pb-2 transition-colors hover:border-oilgreen hover:bg-green50"
        @click="emit('add', item)"
      >
        <img
          :src="furnitureImage(item.kind)"
          alt=""
          class="size-16 object-contain"
          draggable="false"
        />
        <span class="mt-1 text-xs font-medium">{{ item.name }}</span>
      </button>
    </li>
  </ul>
</template>
