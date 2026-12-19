import { describe, expect, it } from 'vitest'

import { filterError, filterFromQuery, filterToQuery, isFiltered } from './filter'

describe('견적 요청 필터', () => {
  it('주소의 조건을 읽고 빈 조건은 보내지 않는다', () => {
    const filter = filterFromQuery({ fromRegion: 'SEOUL', moveType: ['HOME', 'OFFICE'], page: '2' })
    expect(filter).toEqual({ fromRegion: 'SEOUL', toRegion: '', moveDateFrom: '', moveDateTo: '', moveType: '' })
    expect(filterToQuery(filter)).toEqual({ fromRegion: 'SEOUL' })
    expect(isFiltered(filter)).toBe(true)
    expect(isFiltered(filterFromQuery({ page: '2' }))).toBe(false)
  })

  it('이사일 시작이 끝보다 늦으면 알린다', () => {
    const base = filterFromQuery({})
    expect(filterError({ ...base, moveDateFrom: '2027-01-02', moveDateTo: '2027-01-01' })).not.toBe('')
    expect(filterError({ ...base, moveDateFrom: '2027-01-01', moveDateTo: '2027-01-01' })).toBe('')
    expect(filterError({ ...base, moveDateFrom: '2027-01-02' })).toBe('')
  })
})
