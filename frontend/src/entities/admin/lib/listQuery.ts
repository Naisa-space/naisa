import { ApiClientError } from '@/shared/api'

/** 관리자 화면이 나눠 안내하는 조회 실패 */
export interface AdminFailure {
  kind: 'FORBIDDEN' | 'NOT_FOUND' | 'INVALID' | 'ERROR'
  message?: string
}

export function toAdminFailure(error: unknown): AdminFailure {
  if (!(error instanceof ApiClientError)) return { kind: 'ERROR' }
  if (error.status === 403) return { kind: 'FORBIDDEN' }
  if (error.status === 404) return { kind: 'NOT_FOUND' }
  if (error.status === 400) return { kind: 'INVALID', message: error.message }
  return { kind: 'ERROR' }
}

/** 주소의 값이 정해진 선택지일 때만 쓴다. 손으로 고친 값은 무시한다. */
export const pickOption = <T extends string>(value: unknown, options: readonly T[]): T | undefined =>
  options.find((option) => option === value)

const DAY_MS = 86_400_000

/** 보내기 전에 기간을 확인한다. 문제가 없으면 빈 문자열 */
export function periodError(from: string, to: string, maxDays?: number): string {
  if (!from || !to) return ''
  const days = (Date.parse(to) - Date.parse(from)) / DAY_MS + 1
  if (days < 1) return '시작일이 종료일보다 늦어요.'
  return maxDays && days > maxDays ? `기간은 ${maxDays}일까지 고를 수 있어요.` : ''
}
