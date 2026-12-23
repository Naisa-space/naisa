import { apiClient, type ApiSuccessResponse, getCsrfToken } from '@/shared/api'
import type { PolledJob } from '@/shared/lib/waitForJob'

/** 서버 PlanLayout.DOORS와 같다. entities를 가져오지 않으려고 따로 적는다. */
type DoorType = 'swing' | 'double' | 'sliding' | 'folding' | 'open'

/** AI가 읽은 평면도 구조. 서버 PlanLayout과 같다. 좌표는 이미지 기준 0~1000(벽 중심선)이다. */
export interface ScannedLayout {
  /** 평면도가 아니면 false. 이때 rooms는 비어 있다. */
  plan: boolean
  /** 실제 길이를 아는 선분 */
  scale: { x1: number; y1: number; x2: number; y2: number; mm: number }
  rooms: ScannedRoom[]
}

export interface ScannedRoom {
  name: string
  x: number
  y: number
  w: number
  h: number
  /** 한 공간을 나눈 사각형끼리 같은 1 이상의 번호. 나누지 않은 방은 0. 예전 결과에는 없다. */
  space?: number
  openings: ScannedOpening[]
}

/**
 * from·to는 벽을 따라 잰 0~1000 좌표다. 위·아래 벽은 x, 왼쪽·오른쪽 벽은 y.
 * hinge는 문의 경첩이 from 쪽(start)인지 to 쪽(end)인지, swing은 이 방 안(in)·밖(out)으로 열리는지다.
 */
export interface ScannedOpening {
  type: 'door' | 'window'
  wall: 'north' | 'east' | 'south' | 'west'
  from: number
  to: number
  hinge: 'start' | 'end'
  swing: 'in' | 'out'
  /** 문 종류. 예전 결과에는 없고, 없으면 여닫이다. */
  door?: DoorType
}

export interface FloorPlanScan extends PolledJob {
  layout: ScannedLayout | null
  error: string | null
  /** 같은 이미지의 이전 결과를 다시 쓴 것 */
  cached: boolean
}

export interface ScanOptions {
  /** 이전 결과를 쓰지 않고 다시 인식한다. */
  fresh?: boolean
  /** 다시 인식할 때 덧붙이는 요청(100자 이하) */
  hint?: string
  signal?: AbortSignal
}

const scansUrl = (projectId: number) => `/projects/${projectId}/floor-plan-scans`

/** 평면도 이미지를 올려 인식을 맡긴다. 서버는 바로 202로 작업을 돌려주고, 끝나면 fetchFloorPlanScan으로 결과를 받는다. */
export async function requestFloorPlanScan(
  projectId: number,
  image: Blob,
  { fresh = false, hint, signal }: ScanOptions = {},
): Promise<FloorPlanScan> {
  const { data } = await apiClient.post<ApiSuccessResponse<FloorPlanScan>>(
    scansUrl(projectId),
    image,
    {
      params: { fresh: fresh || undefined, hint: hint?.trim() || undefined },
      headers: {
        'Content-Type': image.type || 'application/octet-stream',
        'X-XSRF-TOKEN': await getCsrfToken(),
      },
      timeout: 60_000,
      signal,
    },
  )
  return data.data
}

export async function fetchFloorPlanScan(
  projectId: number,
  scanId: number,
  signal?: AbortSignal,
): Promise<FloorPlanScan> {
  const { data } = await apiClient.get<ApiSuccessResponse<FloorPlanScan>>(
    `${scansUrl(projectId)}/${scanId}`,
    { signal },
  )
  return data.data
}
