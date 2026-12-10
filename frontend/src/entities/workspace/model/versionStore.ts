import { defineStore } from 'pinia'
import { ref, shallowRef } from 'vue'

import { deleteVersion, fetchVersions, saveVersion } from '../api/versionRepository'
import type { Workspace, WorkspaceVersion } from './types'

/** 이름 없는 자동 버전은 최근 것만 남긴다. 이름을 붙인 버전은 지우지 않는다. */
const AUTO_LIMIT = 30

/** 열려 있는 워크스페이스의 버전 기록 */
export const useVersionStore = defineStore('workspace-version', () => {
  const items = shallowRef<WorkspaceVersion[]>([])
  const status = ref<'loading' | 'ready' | 'error'>('loading')
  let openedId = ''

  async function load(workspaceId: string) {
    openedId = workspaceId
    items.value = []
    status.value = 'loading'
    try {
      const versions = await fetchVersions(workspaceId)
      if (openedId !== workspaceId) return
      items.value = versions
      status.value = 'ready'
    } catch {
      if (openedId === workspaceId) status.value = 'error'
    }
  }

  /** 이름이 없으면 자동 버전이다. 직전 버전과 내용이 같은 자동 버전은 만들지 않는다. */
  async function record({ id, pages }: Workspace, name = '') {
    const versions = await fetchVersions(id)
    if (!name && JSON.stringify(versions[0]?.pages) === JSON.stringify(pages)) return
    const version: WorkspaceVersion = {
      id: crypto.randomUUID(),
      workspaceId: id,
      name,
      createdAt: new Date().toISOString(),
      pages,
    }
    await saveVersion(version)
    const expired = [version, ...versions].filter((item) => !item.name).slice(AUTO_LIMIT)
    await Promise.all(expired.map(deleteVersion))
    if (openedId === id)
      items.value = [version, ...versions].filter((item) => !expired.includes(item))
  }

  return { items, status, load, record }
})
