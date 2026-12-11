import { defineStore } from 'pinia'
import { ref, shallowRef } from 'vue'

import { fetchServerVersion, fetchServerVersions, saveServerVersion } from '../api/versionApi'
import { deleteVersion, fetchVersions, saveVersion } from '../api/versionRepository'
import { isSharedId } from '../api/sharedWorkspaceApi'
import type { LoadedVersion, Workspace, WorkspaceVersion } from './types'

/** 이름 없는 자동 버전은 최근 것만 남긴다. 이름을 붙인 버전은 지우지 않는다. 서버도 같은 규칙이다. */
const AUTO_LIMIT = 30

const newest = (a: WorkspaceVersion, b: WorkspaceVersion) => b.createdAt.localeCompare(a.createdAt)

/**
 * 열려 있는 워크스페이스의 버전 기록.
 * 함께 편집하는 워크스페이스는 서버에 저장하고, 서버로 옮기기 전 이 브라우저에 남긴 버전도 함께 보여 준다.
 */
export const useVersionStore = defineStore('workspace-version', () => {
  const items = shallowRef<WorkspaceVersion[]>([])
  const status = ref<'loading' | 'ready' | 'error'>('loading')
  let openedId = ''

  async function list(workspaceId: string): Promise<WorkspaceVersion[]> {
    if (!isSharedId(workspaceId)) return fetchVersions(workspaceId)
    // 이 브라우저의 기록을 읽지 못해도 서버 기록은 보여 준다.
    const [server, local] = await Promise.all([
      fetchServerVersions(workspaceId),
      fetchVersions(workspaceId).catch(() => []),
    ])
    return [...server, ...local.map((version) => ({ ...version, local: true }))].sort(newest)
  }

  /** @param quiet 이미 보이는 목록을 그대로 두고 새로 받는다. 다른 참여자가 저장한 버전을 받을 때 쓴다. */
  async function load(workspaceId: string, quiet = false) {
    const keep = quiet && openedId === workspaceId && status.value === 'ready'
    openedId = workspaceId
    if (!keep) {
      items.value = []
      status.value = 'loading'
    }
    try {
      const versions = await list(workspaceId)
      if (openedId !== workspaceId) return
      items.value = versions
      status.value = 'ready'
    } catch {
      if (openedId === workspaceId && !keep) status.value = 'error'
    }
  }

  /** 서버 버전은 페이지를 받아 온다. */
  async function open(version: WorkspaceVersion): Promise<LoadedVersion> {
    if (version.pages) return version as LoadedVersion
    return fetchServerVersion(version.workspaceId, version.id)
  }

  /**
   * 이름이 없으면 자동 버전이다. 직전 버전과 내용이 같은 자동 버전은 만들지 않는다.
   * 함께 편집하는 워크스페이스는 서버가 가진 지금 배치를 남기므로 페이지를 보내지 않는다.
   */
  async function record({ id, pages }: Workspace, name = '') {
    if (isSharedId(id)) {
      const saved = await saveServerVersion(id, name)
      if (openedId === id)
        items.value = [saved, ...items.value.filter((item) => item.id !== saved.id)]
      return
    }
    const versions = await fetchVersions(id)
    if (!name && JSON.stringify(versions[0]?.pages) === JSON.stringify(pages)) return
    const version: LoadedVersion = {
      id: crypto.randomUUID(),
      workspaceId: id,
      name,
      createdAt: new Date().toISOString(),
      pageCount: pages.length,
      pages,
    }
    await saveVersion(version)
    const expired = [version, ...versions].filter((item) => !item.name).slice(AUTO_LIMIT)
    await Promise.all(expired.map(deleteVersion))
    if (openedId === id)
      items.value = [version, ...versions].filter((item) => !expired.includes(item))
  }

  return { items, status, load, open, record }
})
