import { describe, expect, it } from 'vitest'

import { ratingText } from './reviewText'

describe('ratingText', () => {
  it('평균은 소수 첫째 자리로, 리뷰 수와 함께 보여 준다', () => {
    expect(ratingText({ rating: 4, reviewCount: 2 })).toBe('평점 4.0 · 리뷰 2개')
    expect(ratingText({ rating: 4.3, reviewCount: 1234 })).toBe('평점 4.3 · 리뷰 1,234개')
  })

  it('리뷰가 없으면 0점이 아니라 평점 없음이다', () => {
    expect(ratingText({ rating: null, reviewCount: 0 })).toBe('평점 없음')
  })
})
