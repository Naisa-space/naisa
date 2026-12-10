<script setup lang="ts">
import { UiSegmentedControl, UiTextField } from '@naisa/ui'
import { reactive, watch } from 'vue'

import { type Furniture, FURNITURE_STATUS_LABEL, type FurnitureStatus } from '@/entities/workspace'

const { item } = defineProps<{ item: Furniture }>()
const emit = defineEmits<{
  change: [change: Partial<Pick<Furniture, 'name' | 'status' | 'width' | 'depth' | 'height'>>]
}>()

const MAX_SIZE = 6000
const sizes = [
  { key: 'width', label: '가로(mm)' },
  { key: 'depth', label: '깊이(mm)' },
  { key: 'height', label: '높이(mm)' },
] as const
const statuses = (Object.entries(FURNITURE_STATUS_LABEL) as [FurnitureStatus, string][]).map(
  ([value, label]) => ({ value, label }),
)

const draft = reactive({ name: '', width: 0, depth: 0, height: 0 })
watch(
  () => [item.id, item.name, item.width, item.depth, item.height],
  () => {
    const { name, width, depth, height } = item
    Object.assign(draft, { name, width, depth, height })
  },
  { immediate: true },
)

const invalid = (value: number) => !Number.isFinite(value) || value < 10 || value > MAX_SIZE
const commitSize = (key: (typeof sizes)[number]['key']) => {
  if (!invalid(draft[key]) && draft[key] !== item[key]) emit('change', { [key]: draft[key] })
}
const commitName = () => {
  if (draft.name.trim() && draft.name.trim() !== item.name)
    emit('change', { name: draft.name.trim() })
}
</script>

<template>
  <div class="flex flex-col gap-4">
    <UiTextField
      v-model="draft.name"
      label="가구 이름"
      maxlength="30"
      :error="draft.name.trim() ? '' : '이름을 입력해 주세요'"
      @change="commitName"
    />
    <div class="grid grid-cols-3 gap-2">
      <UiTextField
        v-for="size in sizes"
        :key="size.key"
        v-model="draft[size.key]"
        type="number"
        :label="size.label"
        :error="invalid(draft[size.key]) ? '10~6,000' : ''"
        @change="commitSize(size.key)"
      />
    </div>
    <UiSegmentedControl
      :model-value="item.status"
      class="w-full"
      label="가구 분류"
      :options="statuses"
      @update:model-value="emit('change', { status: $event })"
    />
  </div>
</template>
