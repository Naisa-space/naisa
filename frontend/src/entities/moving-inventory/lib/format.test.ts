import { describe, expect, it } from 'vitest'

import { formatDimensions, formatVolume } from './format'

describe('이삿짐 표시 형식', () => {
  it('서버 m³ 값을 표시할 때만 소수 둘째 자리로 반올림한다', () => {
    expect(formatVolume(1.296)).toBe('1.30 m³')
    expect(formatVolume(2.8623125)).toBe('2.86 m³')
    expect(formatVolume(0)).toBe('0.00 m³')
    expect(formatVolume(1234.5)).toBe('1,234.50 m³')
  })

  it('아주 작은 부피를 0으로 보이게 하지 않는다', () => {
    expect(formatVolume(0.0012)).toBe('0.01 m³ 미만')
  })

  it('없는 치수는 물음표로 표시한다', () => {
    expect(formatDimensions({ widthMm: 1800, depthMm: 800, heightMm: 900 })).toBe('1,800 × 800 × 900 mm')
    expect(formatDimensions({ widthMm: 400.5, depthMm: null, heightMm: 250 })).toBe('400.5 × ? × 250 mm')
    expect(formatDimensions({ widthMm: null, depthMm: null, heightMm: null })).toBe('치수 없음')
  })
})
