import { defineStore } from 'pinia'
import { ref } from 'vue'

import { fetchProjects } from '../api/projectApi'
import type { Project, ProjectPage } from './types'

export const useProjectStore = defineStore('projects', () => {
  const items = ref<Project[]>([])
  const status = ref<'idle' | 'loading' | 'ready' | 'error'>('idle')
  const page = ref(0)
  const totalPages = ref(0)
  const totalElements = ref(0)

  async function load(nextPage = page.value): Promise<void> {
    status.value = 'loading'
    try {
      const result: ProjectPage = await fetchProjects(nextPage)
      items.value = result.content
      page.value = result.page
      totalPages.value = result.totalPages
      totalElements.value = result.totalElements
      status.value = 'ready'
    } catch {
      status.value = 'error'
    }
  }

  return { items, status, page, totalPages, totalElements, load }
})
