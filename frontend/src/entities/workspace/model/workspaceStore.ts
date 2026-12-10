import { defineStore } from 'pinia'
import { computed, ref, shallowRef } from 'vue'

import { copyFloorPlanImages, deleteFloorPlanImages } from '../api/floorPlanImages'
import { copyVersions, deleteVersions } from '../api/versionRepository'
import { deleteWorkspace, fetchWorkspaces, saveWorkspace } from '../api/workspaceRepository'
import { coverPage } from './page'
import type { Workspace } from './types'

/** 보관함에 저장된 워크스페이스 목록 */
export const useWorkspaceStore = defineStore('workspace', () => {
  // 저장된 값은 항상 통째로 바꾼다. 반응형으로 감싸면 IndexedDB에 복사할 수 없다.
  const items = shallowRef<Workspace[]>([])
  const status = ref<'idle' | 'loading' | 'ready' | 'error'>('idle')

  const sorted = computed(() =>
    [...items.value].sort((a, b) => b.updatedAt.localeCompare(a.updatedAt)),
  )
  /** 홈에서 이어서 작업할 워크스페이스 */
  const recent = computed(() => sorted.value.find(coverPage))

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
    await deleteWorkspace(id)
    items.value = items.value.filter((item) => item.id !== id)
    // 작업은 이미 지워졌으므로 이미지와 버전 정리에 실패해도 삭제 실패로 알리지 않는다.
    await Promise.allSettled([deleteFloorPlanImages(id), deleteVersions(id)])
  }

  /** 서버로 옮겨 ID가 바뀌어도 이 브라우저의 평면도 이미지와 버전 기록을 이어서 쓴다. */
  async function copyRecords(from: string, to: string) {
    await copyFloorPlanImages(from, to)
    await copyVersions(from, to)
  }

  return { items, sorted, recent, status, load, save, remove, copyRecords }
})
