import { expect, it } from 'vitest'
import { isOnboardingRoute } from './isOnboardingRoute'

it('covers only the onboarding intro and onboarding quick test', () => {
  expect(isOnboardingRoute({ name: 'mibt-onboarding', params: {}, query: {} })).toBe(true)
  expect(isOnboardingRoute({ name: 'mibt-test', params: { mode: 'quick' }, query: { onboarding: '1' } })).toBe(true)
  expect(isOnboardingRoute({ name: 'mibt-test', params: { mode: 'quick' }, query: {} })).toBe(false)
  expect(isOnboardingRoute({ name: 'mibt-test', params: { mode: 'detailed' }, query: { onboarding: '1' } })).toBe(false)
  expect(isOnboardingRoute({ name: 'mibt-intro', params: {}, query: {} })).toBe(false)
  expect(isOnboardingRoute({ name: 'mibt-result', params: { resultId: '1' }, query: {} })).toBe(false)
})
