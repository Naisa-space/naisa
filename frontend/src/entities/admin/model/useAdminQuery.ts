import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import type { AdminListQuery } from './quote'

const PAGE_SIZE = 20

/** 관리자 목록의 조건을 주소에 둔다. 새로고침과 상세에서 돌아올 때도 같은 목록이 보인다. */
export function useAdminQuery() {
  const route = useRoute()
  const router = useRouter()
  const text = (key: string): string | undefined => {
    const value = route.query[key]
    return typeof value === 'string' && value ? value : undefined
  }
  const number = (key: string): number | undefined => {
    const value = Number(text(key))
    return Number.isSafeInteger(value) && value > 0 ? value : undefined
  }
  const page = computed(() => number('page') ?? 0)
  const common = computed<AdminListQuery>(() => ({
    companyId: number('companyId'),
    q: text('q'),
    from: text('from'),
    to: text('to'),
    page: page.value,
    size: PAGE_SIZE,
  }))

  /** 조건을 바꾸면 첫 쪽부터 다시 본다. */
  const filter = (query: Record<string, string | undefined>) =>
    router.replace({ query: { ...route.query, page: undefined, ...query } })
  const goPage = (value: number) => filter({ page: value > 0 ? String(value) : undefined })

  return { text, number, page, common, filter, goPage }
}
