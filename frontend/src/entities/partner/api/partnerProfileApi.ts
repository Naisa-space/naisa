import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { PartnerBusinessStatus, PartnerOptions, PartnerProfile, PartnerProfileInput } from '../model/types'

const path = '/partner/me'
const csrf = async () => ({ headers: { 'X-XSRF-TOKEN': await getCsrfToken() } })

export async function fetchPartnerProfile(): Promise<PartnerProfile> {
  const { data } = await apiClient.get<ApiSuccessResponse<PartnerProfile>>(path)
  return data.data
}

/** 지역·이사 유형·부가 서비스의 코드와 표시 이름. 값의 기준은 서버다. */
export async function fetchPartnerOptions(): Promise<PartnerOptions> {
  const { data } = await apiClient.get<ApiSuccessResponse<PartnerOptions>>('/partner-options')
  return data.data
}

export async function updatePartnerProfile(input: PartnerProfileInput): Promise<PartnerProfile> {
  const { data } = await apiClient.put<ApiSuccessResponse<PartnerProfile>>(`${path}/profile`, input, await csrf())
  return data.data
}

export async function updatePartnerRegions(regions: string[]): Promise<PartnerProfile> {
  const { data } = await apiClient.put<ApiSuccessResponse<PartnerProfile>>(`${path}/regions`, { regions }, await csrf())
  return data.data
}

export async function updatePartnerServices(moveTypes: string[], serviceOptions: string[]): Promise<PartnerProfile> {
  const { data } = await apiClient.put<ApiSuccessResponse<PartnerProfile>>(
    `${path}/services`,
    { moveTypes, serviceOptions },
    await csrf(),
  )
  return data.data
}

export async function updateBusinessStatus(status: PartnerBusinessStatus): Promise<PartnerProfile> {
  const { data } = await apiClient.patch<ApiSuccessResponse<PartnerProfile>>(
    `${path}/business-status`,
    { status },
    await csrf(),
  )
  return data.data
}
