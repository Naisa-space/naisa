import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

import type { BusinessInfo, PartnerApplication, PartnerDocumentType } from '../model/types'

const path = '/partner-applications/me'
const csrf = async () => ({ 'X-XSRF-TOKEN': await getCsrfToken() })

/** 신청이 없으면 null */
export async function fetchMyApplication(): Promise<PartnerApplication | null> {
  const { data } = await apiClient.get<ApiSuccessResponse<PartnerApplication | null>>(path)
  return data.data
}

/** 이미 신청이 있으면 서버가 새로 만들지 않고 기존 신청을 돌려준다. */
export async function startApplication(companyName: string): Promise<PartnerApplication> {
  const { data } = await apiClient.post<ApiSuccessResponse<PartnerApplication>>(
    path,
    { companyName },
    { headers: await csrf() },
  )
  return data.data
}

export async function saveBusinessInfo(info: BusinessInfo): Promise<PartnerApplication> {
  const { data } = await apiClient.put<ApiSuccessResponse<PartnerApplication>>(path, info, {
    headers: await csrf(),
  })
  return data.data
}

/** 본문은 파일 그대로다(멀티파트 아님). 형식은 서버가 파일 내용으로 판단한다. */
export async function uploadDocument(
  type: PartnerDocumentType,
  file: Blob & { name?: string },
  onProgress?: (percent: number) => void,
): Promise<PartnerApplication> {
  const { data } = await apiClient.post<ApiSuccessResponse<PartnerApplication>>(`${path}/documents`, file, {
    params: { type, fileName: file.name },
    headers: { ...(await csrf()), 'Content-Type': 'application/octet-stream' },
    onUploadProgress: (event) => {
      if (onProgress && event.total) onProgress(Math.round((event.loaded / event.total) * 100))
    },
  })
  return data.data
}

export async function deleteDocument(documentId: number): Promise<PartnerApplication> {
  const { data } = await apiClient.delete<ApiSuccessResponse<PartnerApplication>>(
    `${path}/documents/${documentId}`,
    { headers: await csrf() },
  )
  return data.data
}

/** 본인 증빙 파일. 인증 헤더가 필요해 링크 대신 Blob으로 받는다. */
export async function downloadDocument(documentId: number): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(`${path}/documents/${documentId}`, { responseType: 'blob' })
  return data
}

/** 이미 심사 중이면 서버가 그대로 돌려준다. */
export async function submitApplication(): Promise<PartnerApplication> {
  const { data } = await apiClient.post<ApiSuccessResponse<PartnerApplication>>(`${path}/submit`, null, {
    headers: await csrf(),
  })
  return data.data
}
