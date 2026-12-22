<script setup lang="ts">
import type { ChatSource } from '@/entities/chat'

/** 답변 아래에 붙는 근거 문서. 같은 문서의 여러 섹션은 한 줄로 묶는다. */
const { sources } = defineProps<{ sources: ChatSource[] }>()

const grouped = () => {
  const byDoc = new Map<string, { title: string; url?: string; sections: string[] }>()
  for (const { docId, title, section, url } of sources) {
    const item = byDoc.get(docId) ?? { title, url, sections: [] }
    if (!item.sections.includes(section)) item.sections.push(section)
    byDoc.set(docId, item)
  }
  return [...byDoc.entries()].map(([docId, item]) => ({ docId, ...item }))
}
</script>

<template>
  <section class="mt-2 whitespace-normal border-t border-gray200 pt-2" aria-label="답변 근거">
    <p class="text-gray500-small">근거 문서</p>
    <ul class="mt-1 flex flex-col gap-1">
      <li v-for="item in grouped()" :key="item.docId" class="text-gray700-sub">
        <a
          v-if="item.url"
          :href="item.url"
          target="_blank"
          rel="noopener noreferrer"
          class="font-medium underline underline-offset-2"
          >{{ item.title }}</a
        >
        <span v-else class="font-medium">{{ item.title }}</span>
        <span> · {{ item.sections.join(', ') }}</span>
      </li>
    </ul>
  </section>
</template>
