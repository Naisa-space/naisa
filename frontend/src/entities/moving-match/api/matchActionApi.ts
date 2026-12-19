import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { MatchAction, MovingMatch } from '../model/types'

const paths: Record<MatchAction, string> = {
  CANCEL_SELECTION: 'cancel-selection',
  ACCEPT: 'accept',
  REJECT: 'reject',
  REQUEST_CANCEL: 'cancel-request',
  ACCEPT_CANCEL: 'cancel-request/accept',
  REJECT_CANCEL: 'cancel-request/reject',
  START: 'start',
  COMPLETE: 'complete',
}

/**
 * 매칭 동작. projectId가 있으면 요청자, 없으면 업체 경로를 쓴다.
 * 같은 쪽이 이미 마친 동작을 다시 보내면 서버가 지금 상태를 돌려준다.
 */
export async function runMatchAction(
  { id, projectId }: Pick<MovingMatch, 'id' | 'projectId'>,
  action: MatchAction,
  reason?: string,
): Promise<MovingMatch> {
  const base = projectId === null ? '/partner/matches' : `/projects/${projectId}/matches`
  const headers = { 'X-XSRF-TOKEN': await getCsrfToken() }
  const body = reason ? { reason } : {}
  return (await apiClient.post<ApiSuccessResponse<MovingMatch>>(`${base}/${id}/${paths[action]}`, body, { headers })).data.data
}
