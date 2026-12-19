import type { PartnerRequestQuery } from '@/entities/quote-offer'

export interface RequestFilter {
  fromRegion: string
  toRegion: string
  moveDateFrom: string
  moveDateTo: string
  moveType: string
}

const keys = ['fromRegion', 'toRegion', 'moveDateFrom', 'moveDateTo', 'moveType'] as const

/** 주소의 검색 조건을 읽는다. 없거나 여러 번 적힌 값은 빈 값으로 본다. */
export function filterFromQuery(query: Record<string, unknown>): RequestFilter {
  const read = (key: string) => (typeof query[key] === 'string' ? (query[key] as string) : '')
  return Object.fromEntries(keys.map((key) => [key, read(key)])) as unknown as RequestFilter
}

/** 빈 조건은 보내지 않는다. 주소에서 지우기 위해 undefined로 둔다. */
export function filterToQuery(filter: RequestFilter): Pick<PartnerRequestQuery, (typeof keys)[number]> {
  return Object.fromEntries(keys.map((key) => [key, filter[key] || undefined]))
}

export const isFiltered = (filter: RequestFilter): boolean => keys.some((key) => filter[key] !== '')

/** 서버와 같은 규칙. 문제가 없으면 빈 문자열 */
export const filterError = (filter: RequestFilter): string =>
  filter.moveDateFrom && filter.moveDateTo && filter.moveDateFrom > filter.moveDateTo
    ? '이사일 시작은 끝보다 늦을 수 없어요.'
    : ''
