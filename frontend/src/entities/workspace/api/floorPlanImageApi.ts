import { ApiClientError, apiClient, getCsrfToken } from '@/shared/api'

/** 이미지는 최대 10MB라 느린 연결에서도 끝나도록 기본(10초)보다 길게 기다린다. */
const TIMEOUT = 60_000

const imageUrl = (workspaceId: string, imageId: string) =>
  `/projects/${workspaceId}/floor-plan-images/${encodeURIComponent(imageId)}`

/** 같은 이미지 ID로 다시 올려도 서버는 한 번만 저장한다. 본문은 이미지 파일 그대로다. */
export async function uploadFloorPlanImage(workspaceId: string, imageId: string, image: Blob) {
  await apiClient.put(imageUrl(workspaceId, imageId), image, {
    headers: {
      'Content-Type': image.type || 'application/octet-stream',
      'X-XSRF-TOKEN': await getCsrfToken(),
    },
    timeout: TIMEOUT,
  })
}

/** 서버에 없으면 undefined */
export async function downloadFloorPlanImage(
  workspaceId: string,
  imageId: string,
): Promise<Blob | undefined> {
  try {
    const { data } = await apiClient.get<Blob>(imageUrl(workspaceId, imageId), {
      responseType: 'blob',
      timeout: TIMEOUT,
    })
    return data
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 404) return undefined
    throw error
  }
}
