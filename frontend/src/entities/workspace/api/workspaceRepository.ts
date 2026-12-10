import { upgradeWorkspace } from '../model/page'
import type { Workspace } from '../model/types'

/**
 * 워크스페이스 API 계약이 정해지기 전까지 이 브라우저(localStorage)에 저장한다.
 * 서버로 바꿀 때 이 파일만 교체할 수 있도록 함수는 모두 비동기다.
 */
const STORAGE_KEY = 'naisa:workspaces:v1'

function read(): Workspace[] {
  const raw = localStorage.getItem(STORAGE_KEY)
  if (!raw) return []
  const parsed: unknown = JSON.parse(raw)
  if (!Array.isArray(parsed)) throw new Error('저장된 작업 형식이 올바르지 않습니다.')
  return (parsed as Workspace[]).map(upgradeWorkspace)
}

const write = (items: Workspace[]) => localStorage.setItem(STORAGE_KEY, JSON.stringify(items))

export async function fetchWorkspaces(): Promise<Workspace[]> {
  return read()
}

export async function saveWorkspace(workspace: Workspace): Promise<void> {
  write([workspace, ...read().filter(({ id }) => id !== workspace.id)])
}

export async function deleteWorkspace(id: string): Promise<void> {
  write(read().filter((item) => item.id !== id))
}
