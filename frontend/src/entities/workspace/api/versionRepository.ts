import type { LoadedVersion } from '../model/types'
import { runInStore, workspaceRange } from './database'

/** 이 브라우저에만 있는 워크스페이스의 버전 기록. 서버로 옮긴 워크스페이스는 옮기기 전 기록만 남는다. */
const STORE = 'workspace-versions'

/** 최근 버전부터. 페이지 수를 기록하기 전에 저장한 버전도 있어 페이지로 센다. */
export async function fetchVersions(workspaceId: string): Promise<LoadedVersion[]> {
  const versions = await runInStore<LoadedVersion[]>(STORE, 'readonly', (store) =>
    store.getAll(workspaceRange(workspaceId)),
  )
  return versions
    .map((version) => ({ ...version, pageCount: version.pages.length }))
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
}

export const saveVersion = (version: LoadedVersion) =>
  runInStore(STORE, 'readwrite', (store) => store.put(version, [version.workspaceId, version.id]))

export async function copyVersions(from: string, to: string) {
  for (const version of await fetchVersions(from))
    await saveVersion({ ...version, workspaceId: to })
}

export const deleteVersion = ({ workspaceId, id }: Pick<LoadedVersion, 'workspaceId' | 'id'>) =>
  runInStore(STORE, 'readwrite', (store) => store.delete([workspaceId, id]))

export const deleteVersions = (workspaceId: string) =>
  runInStore(STORE, 'readwrite', (store) => store.delete(workspaceRange(workspaceId)))
