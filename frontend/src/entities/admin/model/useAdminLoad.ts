import { ref, type Ref, watch } from 'vue'

import { type AdminFailure, toAdminFailure } from '../lib/listQuery'

/**
 * 조건이 바뀔 때마다 다시 읽는다. 늦게 온 이전 응답은 버린다.
 * reset이면 대상이 바뀐 순간 이전 내용을 지운다(상세 화면).
 */
export function useAdminLoad<S, T>(source: () => S, fetcher: (value: S) => Promise<T>, reset = false) {
  const data = ref(null) as Ref<T | null>
  const failure = ref<AdminFailure | null>(null)
  const loading = ref(false)
  let generation = 0

  async function load(): Promise<void> {
    const current = ++generation
    loading.value = true
    failure.value = null
    try {
      const loaded = await fetcher(source())
      if (current === generation) data.value = loaded
    } catch (error) {
      if (current === generation) failure.value = toAdminFailure(error)
    } finally {
      if (current === generation) loading.value = false
    }
  }

  /** 조치 응답처럼 더 새로운 내용을 바로 반영한다. 진행 중인 조회가 나중에 덮지 못하게 버린다. */
  function set(value: T): void {
    generation++
    data.value = value
    failure.value = null
    loading.value = false
  }

  watch(source, () => {
    if (reset) data.value = null
    void load()
  }, { immediate: true })

  return { data, failure, loading, load, set }
}
