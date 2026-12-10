import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

import { deleteFloorPlanImages } from '../api/floorPlanImages'
import { deleteWorkspace, fetchWorkspaces, saveWorkspace } from '../api/workspaceRepository'
import type { Workspace } from './types'

/** 보관함에 저장된 워크스페이스 목록 */
export const useWorkspaceStore = defineStore('workspace', () => {
  const items = ref<Workspace[]>([])
  const status = ref<'idle' | 'loading' | 'ready' | 'error'>('idle')

  const sorted = computed(() =>
    [...items.value].sort((a, b) => b.updatedAt.localeCompare(a.updatedAt)),
  )
  /** 홈에서 이어서 작업할 워크스페이스 */
  const recent = computed(() => sorted.value.find(({ rooms }) => rooms.length > 0))

  async function load() {
    status.value = 'loading'
    try {
      items.value = await fetchWorkspaces()
      status.value = 'ready'
    } catch {
      status.value = 'error'
    }
  }

  async function save(workspace: Workspace) {
    await saveWorkspace(workspace)
    items.value = [workspace, ...items.value.filter(({ id }) => id !== workspace.id)]
  }

  async function remove(id: string) {
    const target = items.value.find((item) => item.id === id)
    await deleteWorkspace(id)
    items.value = items.value.filter((item) => item.id !== id)
    // 작업은 이미 지워졌으므로 이미지 정리에 실패해도 삭제 실패로 알리지 않는다.
    if (target?.floorPlan) await deleteFloorPlanImages(id).catch(() => undefined)
  }

  return { items, sorted, recent, status, load, save, remove }
})
