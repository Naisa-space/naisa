import { beforeEach, describe, expect, it, vi } from 'vitest'

import { apiClient, getCsrfToken } from '@/shared/api'

import { applyMibtToProject, getMibtHistory, getMibtQuestions, submitMibtAnswers } from './mibtApi'

vi.mock('@/shared/api', () => ({
  apiClient: { get: vi.fn(), post: vi.fn(), put: vi.fn() },
  getCsrfToken: vi.fn(),
}))

describe('MIBT API contract', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    vi.mocked(getCsrfToken).mockResolvedValue('test-csrf')
  })

  it('uses server questions and their exact version for submission', async () => {
    const set = {
      mode: 'DETAILED',
      version: 'detailed-v2',
      testVersion: 2,
      totalCount: 30,
      questions: [],
    }
    vi.mocked(apiClient.get).mockResolvedValue({ data: { data: set } })
    expect(await getMibtQuestions('DETAILED')).toEqual(set)
    expect(apiClient.get).toHaveBeenCalledWith('/mibt/questions', { params: { mode: 'DETAILED' } })
    const answers = [{ questionId: 'D01', optionId: 'D01_B' }]
    vi.mocked(apiClient.post).mockResolvedValue({ data: { data: { id: 8 } } })
    await submitMibtAnswers('DETAILED', set.version, answers)
    expect(apiClient.post).toHaveBeenCalledWith(
      '/mibt/results',
      {
        mode: 'DETAILED',
        questionVersion: 'detailed-v2',
        answers,
      },
      { headers: { 'X-XSRF-TOKEN': 'test-csrf' } },
    )
  })

  it('applies only a saved result ID with CSRF and retrieves history', async () => {
    vi.mocked(apiClient.put).mockResolvedValue({})
    await applyMibtToProject(3, 8)
    expect(apiClient.put).toHaveBeenCalledWith(
      '/projects/3/mibt-preference',
      { resultId: 8 },
      {
        headers: { 'X-XSRF-TOKEN': 'test-csrf' },
      },
    )
    vi.mocked(apiClient.get).mockResolvedValue({ data: { data: [{ id: 8 }, { id: 4 }] } })
    expect(await getMibtHistory()).toEqual([{ id: 8 }, { id: 4 }])
  })
})
