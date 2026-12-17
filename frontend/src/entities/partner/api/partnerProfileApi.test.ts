import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import {
  fetchPartnerOptions,
  fetchPartnerProfile,
  updateBusinessStatus,
  updatePartnerProfile,
  updatePartnerRegions,
  updatePartnerServices,
} from './partnerProfileApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), put: vi.fn(), patch: vi.fn() },
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))

const respond = (data?: unknown) => ({ data: { success: true, data } }) as never
const csrf = { headers: { 'X-XSRF-TOKEN': 'csrf-token' } }

beforeEach(() => vi.clearAllMocks())

describe('이사업체 프로필 API', () => {
  it('본인 업체 경로만 쓴다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue(respond({ id: 1 }))
    await fetchPartnerProfile()
    await fetchPartnerOptions()
    expect(apiClient.get).toHaveBeenNthCalledWith(1, '/partner/me')
    expect(apiClient.get).toHaveBeenNthCalledWith(2, '/partner-options')

    vi.mocked(apiClient.put).mockResolvedValue(respond({ id: 1 }))
    const input = { name: 'a', representativeName: 'b', phone: '010', businessAddress: 'c', introduction: null }
    await updatePartnerProfile(input)
    expect(apiClient.put).toHaveBeenCalledWith('/partner/me/profile', input, csrf)
    await updatePartnerRegions(['SEOUL'])
    expect(apiClient.put).toHaveBeenCalledWith('/partner/me/regions', { regions: ['SEOUL'] }, csrf)
    await updatePartnerServices(['HOME'], ['CLEANING'])
    expect(apiClient.put).toHaveBeenCalledWith('/partner/me/services',
      { moveTypes: ['HOME'], serviceOptions: ['CLEANING'] }, csrf)

    vi.mocked(apiClient.patch).mockResolvedValue(respond({ id: 1 }))
    await updateBusinessStatus('PAUSED')
    expect(apiClient.patch).toHaveBeenCalledWith('/partner/me/business-status', { status: 'PAUSED' }, csrf)
  })
})
