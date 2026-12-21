import { apiClient, getCsrfToken, type ApiSuccessResponse } from '@/shared/api'

import type { MibtAnswer, MibtMode, MibtQuestionSet, MibtResult } from '../model/types'

export async function getMibtQuestions(mode: MibtMode): Promise<MibtQuestionSet> {
  const response = await apiClient.get<ApiSuccessResponse<MibtQuestionSet>>('/mibt/questions', {
    params: { mode },
  })
  return response.data.data
}

export async function submitMibtAnswers(
  mode: MibtMode,
  questionVersion: string,
  answers: MibtAnswer[],
): Promise<MibtResult> {
  const token = await getCsrfToken()
  const response = await apiClient.post<ApiSuccessResponse<MibtResult>>(
    '/mibt/results',
    { mode, questionVersion, answers },
    { headers: { 'X-XSRF-TOKEN': token } },
  )
  return response.data.data
}

export async function getMibtResult(resultId: number): Promise<MibtResult> {
  const response = await apiClient.get<ApiSuccessResponse<MibtResult>>(`/mibt/results/${resultId}`)
  return response.data.data
}

export async function getLatestMibtResult(): Promise<MibtResult> {
  const response = await apiClient.get<ApiSuccessResponse<MibtResult>>('/mibt/results/latest')
  return response.data.data
}

export async function skipMibtOnboarding(): Promise<void> {
  const token = await getCsrfToken()
  await apiClient.post('/mibt/onboarding/skip', undefined, {
    headers: { 'X-XSRF-TOKEN': token },
  })
}

export async function getMibtHistory(): Promise<MibtResult[]> {
  const response = await apiClient.get<ApiSuccessResponse<MibtResult[]>>('/mibt/results')
  return response.data.data
}

export async function applyMibtToProject(projectId: number, resultId: number): Promise<void> {
  const token = await getCsrfToken()
  await apiClient.put(
    `/projects/${projectId}/mibt-preference`,
    { resultId },
    {
      headers: { 'X-XSRF-TOKEN': token },
    },
  )
}
