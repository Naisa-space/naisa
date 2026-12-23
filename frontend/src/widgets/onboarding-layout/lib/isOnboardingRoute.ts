import type { RouteLocationNormalizedLoaded } from 'vue-router'

/** 가입 직후 MIBT 온보딩 화면(소개·온보딩 간편 검사). 이 동안은 헤더 없이 화면 전체를 덮는다. */
export function isOnboardingRoute(route: Pick<RouteLocationNormalizedLoaded, 'name' | 'params' | 'query'>): boolean {
  if (route.name === 'mibt-onboarding') return true
  return route.name === 'mibt-test' && route.params.mode === 'quick' && route.query.onboarding === '1'
}
