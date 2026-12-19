import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import {
  approveApplication,
  fetchApplications,
  fetchAuditLogs,
  fetchPartners,
  rejectApplication,
  updatePartnerServiceStatus,
} from './adminApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn(), patch: vi.fn() },
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))

const respond = (data?: unknown) => ({ data: { success: true, data } }) as never
const csrf = { headers: { 'X-XSRF-TOKEN': 'csrf-token' } }

beforeEach(() => vi.clearAllMocks())

describe('관리자 API', () => {
  it('목록은 필터·페이지를 쿼리로 보낸다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue(respond({ content: [] }))
    await fetchApplications({ status: 'PENDING', q: '튼튼', page: 1, size: 20 })
    expect(apiClient.get).toHaveBeenCalledWith('/admin/partner-applications',
      { params: { status: 'PENDING', q: '튼튼', page: 1, size: 20 } })
    await fetchPartners({ serviceStatus: 'SUSPENDED' })
    expect(apiClient.get).toHaveBeenLastCalledWith('/admin/partners', { params: { serviceStatus: 'SUSPENDED' } })
    await fetchAuditLogs({ targetType: 'PARTNER_COMPANY', targetId: 3 })
    expect(apiClient.get).toHaveBeenLastCalledWith('/admin/audit-logs',
      { params: { targetType: 'PARTNER_COMPANY', targetId: 3 } })
  })

  it('승인·반려·이용 상태 변경은 CSRF를 보낸다', async () => {
    vi.mocked(apiClient.post).mockResolvedValue(respond({ id: 3 }))
    await approveApplication(3)
    expect(apiClient.post).toHaveBeenCalledWith('/admin/partner-applications/3/approve', null, csrf)
    await rejectApplication(3, '흐림')
    expect(apiClient.post).toHaveBeenLastCalledWith('/admin/partner-applications/3/reject', { reason: '흐림' }, csrf)
    vi.mocked(apiClient.patch).mockResolvedValue(respond({ id: 3 }))
    await updatePartnerServiceStatus(3, 'ACTIVE')
    expect(apiClient.patch).toHaveBeenCalledWith('/admin/partners/3/service-status', { status: 'ACTIVE', reason: null }, csrf)
  })
})
