import { beforeEach, describe, expect, it, vi } from 'vitest'

import { ApiClientError, apiClient } from '@/shared/api'

import { downloadFloorPlanImage, uploadFloorPlanImage } from './floorPlanImageApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), put: vi.fn() },
  getCsrfToken: vi.fn(async () => 'token'),
}))

beforeEach(() => vi.clearAllMocks())

describe('평면도 이미지 API', () => {
  it('이미지 파일을 본문 그대로 올린다', async () => {
    const image = new Blob(['jpg'], { type: 'image/jpeg' })
    await uploadFloorPlanImage('7', 'a1', image)
    expect(apiClient.put).toHaveBeenCalledWith('/projects/7/floor-plan-images/a1', image, {
      headers: { 'Content-Type': 'image/jpeg', 'X-XSRF-TOKEN': 'token' },
      timeout: 60_000,
    })
  })

  it('서버에 없으면 undefined, 다른 실패는 그대로 알린다', async () => {
    vi.mocked(apiClient.get).mockRejectedValueOnce(new ApiClientError('NETWORK_ERROR', '', 404))
    await expect(downloadFloorPlanImage('7', 'a1')).resolves.toBeUndefined()

    vi.mocked(apiClient.get).mockRejectedValueOnce(new ApiClientError('NETWORK_ERROR', '', 403))
    await expect(downloadFloorPlanImage('7', 'a1')).rejects.toThrow(ApiClientError)

    const image = new Blob(['png'])
    vi.mocked(apiClient.get).mockResolvedValueOnce({ data: image })
    await expect(downloadFloorPlanImage('7', 'a1')).resolves.toBe(image)
    expect(apiClient.get).toHaveBeenLastCalledWith('/projects/7/floor-plan-images/a1', {
      responseType: 'blob',
      timeout: 60_000,
    })
  })
})
