import type { WorkspaceVersion } from '../model/types'
import { runInStore, workspaceRange } from './database'

/** 버전 기록. 서버 저장 계약이 정해지기 전까지 이 브라우저에 둔다. */
const STORE = 'workspace-versions'

/** 최근 버전부터 */
export async function fetchVersions(workspaceId: string): Promise<WorkspaceVersion[]> {
  const versions = await runInStore<WorkspaceVersion[]>(STORE, 'readonly', (store) =>
    store.getAll(workspaceRange(workspaceId)),
  )
  return versions.sort((a, b) => b.createdAt.localeCompare(a.createdAt))
}

export const saveVersion = (version: WorkspaceVersion) =>
  runInStore(STORE, 'readwrite', (store) => store.put(version, [version.workspaceId, version.id]))

export async function copyVersions(from: string, to: string) {
  for (const version of await fetchVersions(from))
    await saveVersion({ ...version, workspaceId: to })
}

export const deleteVersion = ({ workspaceId, id }: WorkspaceVersion) =>
  runInStore(STORE, 'readwrite', (store) => store.delete([workspaceId, id]))

export const deleteVersions = (workspaceId: string) =>
  runInStore(STORE, 'readwrite', (store) => store.delete(workspaceRange(workspaceId)))
