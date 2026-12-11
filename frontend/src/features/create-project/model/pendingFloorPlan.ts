/** 생성 직후 같은 탭의 워크스페이스로 넘길 선택 파일. 서버에는 업로드하지 않는다. */
const pending = new Map<string, File>()

export function stageFloorPlan(workspaceId: string, file: File): void {
  pending.set(workspaceId, file)
}

export function takeFloorPlan(workspaceId: string): File | undefined {
  const file = pending.get(workspaceId)
  pending.delete(workspaceId)
  return file
}
