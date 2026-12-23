<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { UiAlert, UiButton } from '@naisa/ui'
import { fetchInquiryPhoto, fetchInquiryPhotos } from '../api/adminInquiryApi'

const props = defineProps<{ inquiryId: number }>()
const urls = ref<string[]>([])
const loading = ref(true)
const failed = ref(false)
let generation = 0
const clear = () => { urls.value.forEach(URL.revokeObjectURL); urls.value = [] }
async function load(): Promise<void> {
  const current = ++generation
  clear()
  loading.value = true
  failed.value = false
  try {
    const photos = await fetchInquiryPhotos(props.inquiryId)
    // Create URLs only after all requests settle, so a partial failure cannot leak URLs.
    const blobs = await Promise.all(photos.map((photo) => fetchInquiryPhoto(props.inquiryId, photo.id)))
    if (current === generation) urls.value = blobs.map((blob) => URL.createObjectURL(blob))
  } catch {
    if (current === generation) failed.value = true
  } finally {
    if (current === generation) loading.value = false
  }
}
onMounted(load)
onBeforeUnmount(() => { generation++; clear() })
</script>

<template>
  <section aria-label="첨부 사진">
    <p v-if="loading" role="status" class="text-gray500-small">사진을 불러오는 중…</p>
    <UiAlert v-else-if="failed" variant="danger">
      사진을 불러오지 못했어요.
      <template #action><UiButton size="sm" variant="outline" @click="load">다시 시도</UiButton></template>
    </UiAlert>
    <p v-else-if="!urls.length" class="text-gray500-small">첨부 사진이 없어요.</p>
    <div v-else class="grid gap-3 sm:grid-cols-3">
      <a v-for="(url, index) in urls" :key="url" :href="url" target="_blank" rel="noopener noreferrer">
        <img :src="url" :alt="`문의 첨부 사진 ${index + 1}`" class="max-h-64 w-full rounded-card object-contain" />
      </a>
    </div>
  </section>
</template>
