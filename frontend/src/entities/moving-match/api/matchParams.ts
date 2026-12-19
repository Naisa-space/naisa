import type { MatchQuery } from '../model/types'

/** 서버는 state를 여러 번 받는다(state=A&state=B). axios 기본 형식(state[])과 달라 직접 만든다. */
export function matchParams({ state = [], sort, page, size }: MatchQuery): URLSearchParams {
  const params = new URLSearchParams(state.map((value) => ['state', value]))
  for (const [name, value] of Object.entries({ sort, page, size })) if (value !== undefined) params.set(name, String(value))
  return params
}
