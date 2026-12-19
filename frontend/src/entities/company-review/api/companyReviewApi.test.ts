import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient, ApiClientError } from '@/shared/api'

import { isStaleReviewError, reviewErrorMessage } from '../lib/reviewText'
import { answerReview, deleteReview, updateReview, writeReview } from './companyReviewApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))
const csrf = { headers: { 'X-XSRF-TOKEN': 'csrf-token' } }
const respond = (data: unknown) => ({ data: { success: true, data } }) as never
beforeEach(() => vi.clearAllMocks())

describe('이사업체 리뷰 API', () => {
  it('작성은 매칭에, 수정과 삭제는 리뷰에 보낸다', async () => {
    const input = { rating: 5, content: '좋아요' }
    vi.mocked(apiClient.post).mockResolvedValue(respond({ id: 7 }))
    vi.mocked(apiClient.put).mockResolvedValue(respond({ id: 7 }))
    await writeReview(1, 2, input)
    await updateReview(7, input)
    await deleteReview(7)
    expect(apiClient.post).toHaveBeenCalledWith('/projects/1/matches/2/review', input, csrf)
    expect(apiClient.put).toHaveBeenCalledWith('/reviews/7', input, csrf)
    expect(apiClient.delete).toHaveBeenCalledWith('/reviews/7', csrf)
  })

  it('답변은 내 업체의 리뷰에 보낸다', async () => {
    vi.mocked(apiClient.put).mockResolvedValue(respond({ id: 7 }))
    await answerReview(7, '감사합니다')
    expect(apiClient.put).toHaveBeenCalledWith('/partner/reviews/7/answer', { content: '감사합니다' }, csrf)
  })

  it('다른 탭에서 먼저 바뀐 오류를 구분하고 서버 문구를 보여 준다', () => {
    const exists = new ApiClientError('REVIEW_409', '이미 리뷰를 썼습니다.', 409)
    expect(isStaleReviewError(exists)).toBe(true)
    expect(reviewErrorMessage(exists)).toBe('이미 리뷰를 썼습니다.')
    expect(isStaleReviewError(new ApiClientError('REVIEW_403', '권한', 403))).toBe(false)
    expect(reviewErrorMessage(new ApiClientError('COMMON_500', '내부 문구', 500))).not.toContain('내부 문구')
  })
})
