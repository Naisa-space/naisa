import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { CompanyProfile, CompanyReview, MatchReview, ReviewInput, ReviewPage } from '../model/types'

const ofMatch = (projectId: number, matchId: number) => `/projects/${projectId}/matches/${matchId}/review`
const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })

export const fetchMatchReview = async (projectId: number, matchId: number): Promise<MatchReview> =>
  (await apiClient.get<ApiSuccessResponse<MatchReview>>(ofMatch(projectId, matchId))).data.data

/** 매칭마다 하나만 저장된다. 이미 썼으면 409다. */
export const writeReview = async (projectId: number, matchId: number, input: ReviewInput): Promise<CompanyReview> =>
  (await apiClient.post<ApiSuccessResponse<CompanyReview>>(ofMatch(projectId, matchId), input, await csrf())).data.data

export const updateReview = async (reviewId: number, input: ReviewInput): Promise<CompanyReview> =>
  (await apiClient.put<ApiSuccessResponse<CompanyReview>>(`/reviews/${reviewId}`, input, await csrf())).data.data

export async function deleteReview(reviewId: number): Promise<void> {
  await apiClient.delete(`/reviews/${reviewId}`, await csrf())
}

export const fetchCompanyProfile = async (companyId: number): Promise<CompanyProfile> =>
  (await apiClient.get<ApiSuccessResponse<CompanyProfile>>(`/partner-companies/${companyId}`)).data.data

export const fetchCompanyReviews = async (companyId: number, page: number): Promise<ReviewPage> =>
  (await apiClient.get<ApiSuccessResponse<ReviewPage>>(`/partner-companies/${companyId}/reviews`, { params: { page } })).data.data
