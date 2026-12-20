import type { FurnitureKind, FurnitureTone } from '@/entities/workspace'
import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'

/** 사진에서 읽은 가구 사양. 서버 FurnitureSpec과 같다. */
export interface FurnitureSpec {
  /** 가구 사진이 아니면 false */
  furniture: boolean
  kind: FurnitureKind
  width: number
  depth: number
  height: number
  tone: FurnitureTone
  confidence: 'high' | 'medium' | 'low'
}

export interface FurnitureScan {
  id: number
  status: 'PENDING' | 'PROCESSING' | 'DONE' | 'FAILED'
  spec: FurnitureSpec | null
  error: string | null
  /** 같은 사진의 이전 결과를 다시 쓴 것 */
  cached: boolean
}

const scansUrl = (projectId: number) => `/projects/${projectId}/furniture-scans`

/** 사진을 올려 분석을 맡긴다. 서버는 바로 202로 작업을 돌려주고, 끝나면 fetchScan으로 결과를 받는다. */
export async function requestScan(
  projectId: number,
  photo: Blob,
  signal?: AbortSignal,
): Promise<FurnitureScan> {
  const { data } = await apiClient.post<ApiSuccessResponse<FurnitureScan>>(
    scansUrl(projectId),
    photo,
    {
      headers: {
        'Content-Type': photo.type || 'application/octet-stream',
        'X-XSRF-TOKEN': await getCsrfToken(),
      },
      timeout: 60_000,
      signal,
    },
  )
  return data.data
}

export async function fetchScan(
  projectId: number,
  scanId: number,
  signal?: AbortSignal,
): Promise<FurnitureScan> {
  const { data } = await apiClient.get<ApiSuccessResponse<FurnitureScan>>(
    `${scansUrl(projectId)}/${scanId}`,
    { signal },
  )
  return data.data
}
