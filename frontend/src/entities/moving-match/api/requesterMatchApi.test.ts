import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient, ApiClientError } from '@/shared/api'

import { isStaleMatchError, matchErrorMessage } from '../lib/labels'
import { fetchCurrentMatch, selectPartner } from './requesterMatchApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn() },
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))
const csrf = { headers: { 'X-XSRF-TOKEN': 'csrf-token' } }
const respond = (data: unknown) => ({ data: { success: true, data } }) as never
beforeEach(() => vi.clearAllMocks())

describe('사용자 매칭 API', () => {
  it('확인한 견적 버전과 선택 키를 함께 보낸다', async () => {
    vi.mocked(apiClient.post).mockResolvedValue(respond({ id: 1 }))
    const input = { selectKey: 'key', offerId: 3, offerRevision: 2, contactName: '고객', contactPhone: '010-0000-0000' }
    await selectPartner(1, 2, input)
    expect(apiClient.post).toHaveBeenCalledWith('/projects/1/quote-requests/2/matches', input, csrf)
  })

  it('진행 중인 매칭은 상태를 반복해서 보내 하나만 읽는다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue(respond({ content: [] }))
    expect(await fetchCurrentMatch(1)).toBeNull()
    const params = vi.mocked(apiClient.get).mock.calls[0]?.[1]?.params as URLSearchParams
    expect(params.getAll('state')).toEqual(['PENDING', 'CONFIRMED', 'CANCEL_PENDING', 'IN_PROGRESS', 'COMPLETED'])
    expect(params.get('size')).toBe('1')
  })

  it('다른 곳에서 먼저 바뀐 오류를 구분한다', () => {
    const revised = new ApiClientError('OFFER_REVISION_409', '서버 문구', 409)
    expect(isStaleMatchError(revised)).toBe(true)
    expect(matchErrorMessage(revised)).toContain('수정했어요')
    expect(isStaleMatchError(new ApiClientError('COMMON_400', '형식 오류', 400))).toBe(false)
  })
})
