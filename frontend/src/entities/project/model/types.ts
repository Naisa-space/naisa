export type ProjectRole = 'OWNER' | 'EDITOR' | 'VIEWER'

export interface Project {
  id: number
  workspaceId: number
  name: string
  moveDate: string | null
  address: string | null
  role: ProjectRole
  owner: { id: number; displayName: string }
  participantCount: number
  createdAt: string
  updatedAt: string | null
}

export interface ProjectPage {
  content: Project[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export const PROJECT_ROLE_LABEL: Record<ProjectRole, string> = {
  OWNER: '소유자',
  EDITOR: '편집자',
  VIEWER: '조회자',
}
