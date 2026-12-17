import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient } from '@/shared/api'

import {
  deleteDocument,
  fetchMyApplication,
  saveBusinessInfo,
  startApplication,
  submitApplication,
  uploadDocument,
} from './partnerApplicationApi'

vi.mock('@/shared/api', async (original) => ({
  ...(await original<typeof import('@/shared/api')>()),
  apiClient: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() },
  getCsrfToken: vi.fn(async () => 'csrf-token'),
}))

const respond = (data?: unknown) => ({ data: { success: true, data } }) as never
const headers = { 'X-XSRF-TOKEN': 'csrf-token' }

beforeEach(() => vi.clearAllMocks())

describe('이사업체 가입 신청 API', () => {
  it('본인 신청 경로만 쓰고 역할·상태를 보내지 않는다', async () => {
    vi.mocked(apiClient.get).mockResolvedValue(respond(null))
    await expect(fetchMyApplication()).resolves.toBeNull()
    expect(apiClient.get).toHaveBeenCalledWith('/partner-applications/me')

    vi.mocked(apiClient.post).mockResolvedValue(respond({ id: 1 }))
    await startApplication('튼튼이사')
    expect(apiClient.post).toHaveBeenCalledWith('/partner-applications/me', { companyName: '튼튼이사' }, { headers })

    vi.mocked(apiClient.put).mockResolvedValue(respond({ id: 1 }))
    const info = { name: '튼튼이사', businessNumber: '124-81-00998', representativeName: '김대표',
      phone: '010-1234-5678', businessAddress: '서울', introduction: null }
    await saveBusinessInfo(info)
    expect(apiClient.put).toHaveBeenCalledWith('/partner-applications/me', info, { headers })

    await submitApplication()
    expect(apiClient.post).toHaveBeenLastCalledWith('/partner-applications/me/submit', null, { headers })
    vi.mocked(apiClient.delete).mockResolvedValue(respond({ id: 1 }))
    await deleteDocument(3)
    expect(apiClient.delete).toHaveBeenCalledWith('/partner-applications/me/documents/3', { headers })
  })

  it('증빙은 파일 본문 그대로 올리고 진행률을 알린다', async () => {
    vi.mocked(apiClient.post).mockImplementation(async (_url, _body, config) => {
      config?.onUploadProgress?.({ loaded: 50, total: 100 } as never)
      return respond({ id: 1 })
    })
    const progress = vi.fn()
    const file = new File(['%PDF-'], '등록증.pdf', { type: 'application/pdf' })
    await uploadDocument('BUSINESS_REGISTRATION', file, progress)
    expect(apiClient.post).toHaveBeenCalledWith('/partner-applications/me/documents', file, expect.objectContaining({
      params: { type: 'BUSINESS_REGISTRATION', fileName: '등록증.pdf' },
      headers: { ...headers, 'Content-Type': 'application/octet-stream' },
    }))
    expect(progress).toHaveBeenCalledWith(50)
  })
})
