import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { WorkspaceRole } from './sharedWorkspaceApi'

/** 초대로 줄 수 있는 역할. 소유자는 워크스페이스를 만든 사람 한 명이다. */
export type MemberRole = Exclude<WorkspaceRole, 'OWNER'>

export interface WorkspaceMember {
  userId: number
  displayName: string
  role: WorkspaceRole
  /** 소유자는 null */
  joinedAt: string | null
}

/** 워크스페이스마다 하나인 협업자 초대 링크 */
export interface InviteLink {
  code: string
  role: MemberRole
  passwordRequired: boolean
  updatedAt: string
}

/** 초대 링크를 연 사람에게 보여 줄 내용 */
export interface InvitePreview {
  projectId: number
  /** 비밀번호를 건 워크스페이스는 참여하기 전까지 null */
  name: string | null
  ownerDisplayName: string
  role: MemberRole
  passwordRequired: boolean
  /** 이미 참여했으면 지금 역할 */
  joinedRole: WorkspaceRole | null
}

export interface JoinResult {
  projectId: number
  role: WorkspaceRole
  joined: boolean
}

const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })

export const inviteUrl = (code: string) => `${window.location.origin}/invite/${code}`

/** 소유자가 맨 앞이고 나머지는 참여한 순서다. */
export async function fetchMembers(workspaceId: number): Promise<WorkspaceMember[]> {
  const { data } = await apiClient.get<ApiSuccessResponse<WorkspaceMember[]>>(
    `/projects/${workspaceId}/members`,
  )
  return data.data
}

export async function changeMemberRole(
  workspaceId: number,
  userId: number,
  role: MemberRole,
): Promise<WorkspaceMember[]> {
  const { data } = await apiClient.patch<ApiSuccessResponse<WorkspaceMember[]>>(
    `/projects/${workspaceId}/members/${userId}`,
    { role },
    await csrf(),
  )
  return data.data
}

/** 소유자는 누구든 내보내고, 참여자는 자기 자신만 뺄 수 있다(나가기). */
export async function removeMember(workspaceId: number, userId: number): Promise<void> {
  await apiClient.delete(`/projects/${workspaceId}/members/${userId}`, await csrf())
}

/** 링크를 만든 적이 없거나 껐으면 null */
export async function fetchInviteLink(workspaceId: number): Promise<InviteLink | null> {
  const { data } = await apiClient.get<ApiSuccessResponse<InviteLink | undefined>>(
    `/projects/${workspaceId}/invite-link`,
  )
  return data.data ?? null
}

/**
 * 링크가 없으면 만든다. 비밀번호를 쓰면서 password를 비우면 지금 비밀번호를 그대로 둔다.
 */
export async function saveInviteLink(
  workspaceId: number,
  settings: { role: MemberRole; passwordRequired: boolean; password?: string },
): Promise<InviteLink> {
  const { data } = await apiClient.put<ApiSuccessResponse<InviteLink>>(
    `/projects/${workspaceId}/invite-link`,
    settings,
    await csrf(),
  )
  return data.data
}

/** 예전 링크로는 들어오지 못하게 코드를 바꾼다. */
export async function renewInviteCode(workspaceId: number): Promise<InviteLink> {
  const { data } = await apiClient.post<ApiSuccessResponse<InviteLink>>(
    `/projects/${workspaceId}/invite-link/code`,
    undefined,
    await csrf(),
  )
  return data.data
}

export async function deleteInviteLink(workspaceId: number): Promise<void> {
  await apiClient.delete(`/projects/${workspaceId}/invite-link`, await csrf())
}

export async function fetchInvite(code: string): Promise<InvitePreview> {
  const { data } = await apiClient.get<ApiSuccessResponse<InvitePreview>>(
    `/invites/${encodeURIComponent(code)}`,
  )
  return data.data
}

export async function joinInvite(code: string, password?: string): Promise<JoinResult> {
  const { data } = await apiClient.post<ApiSuccessResponse<JoinResult>>(
    `/invites/${encodeURIComponent(code)}/join`,
    password === undefined ? {} : { password },
    await csrf(),
  )
  return data.data
}
