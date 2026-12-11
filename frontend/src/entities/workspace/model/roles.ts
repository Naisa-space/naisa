import type { WorkspaceRole } from '../api/sharedWorkspaceApi'

export const ROLE_LABEL: Record<WorkspaceRole, string> = {
  OWNER: '소유자',
  EDITOR: '편집 가능',
  VIEWER: '보기 전용',
}
