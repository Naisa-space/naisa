<script setup lang="ts">
import { BookOpen, ExternalLink } from '@lucide/vue'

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
  <section class="mt-3 whitespace-normal" aria-label="답변 근거">
    <p class="flex items-center gap-1 text-gray500-small">
      <BookOpen class="size-3.5" aria-hidden="true" /> 참고한 문서
    </p>
    <ul class="mt-1.5 flex flex-wrap gap-1.5">
      <li
        v-for="item in grouped()"
        :key="item.docId"
        class="max-w-full rounded-lg border border-gray200 bg-white px-2.5 py-1.5 text-xs text-gray700"
      >
        <a
          v-if="item.url"
          :href="item.url"
          target="_blank"
          rel="noopener noreferrer"
          class="inline-flex items-center gap-1 font-semibold text-evergreen hover:underline"
          >{{ item.title }}<ExternalLink class="size-3" aria-hidden="true"
        /></a>
        <span v-else class="font-semibold text-black">{{ item.title }}</span>
        <span class="text-gray500"> · {{ item.sections.join(', ') }}</span>
      </li>
    </ul>
  </section>
</template>
