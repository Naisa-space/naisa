import { describe, expect, it } from 'vitest'

import { regionCodeOf } from './region'

describe('시·도 이름 → 지역 코드', () => {
  it('검색 결과 이름을 코드로 바꾼다', () => {
    expect(regionCodeOf('서울')).toBe('SEOUL')
    expect(regionCodeOf('경기')).toBe('GYEONGGI')
    expect(regionCodeOf('강원특별자치도')).toBe('GANGWON')
    expect(regionCodeOf('전북특별자치도')).toBe('JEONBUK')
    expect(regionCodeOf('전라남도')).toBe('JEONNAM')
    expect(regionCodeOf('세종특별자치시')).toBe('SEJONG')
    expect(regionCodeOf('제주특별자치도')).toBe('JEJU')
  })

  it('모르는 이름은 null', () => {
    expect(regionCodeOf('')).toBeNull()
    expect(regionCodeOf('화성')).toBeNull()
  })
})
