import { defineStore } from 'pinia'
import { ref } from 'vue'

import { ApiClientError } from '@/shared/api'

import { fetchMovingInventory } from '../api/movingInventoryApi'
import type { MovingInventory } from './types'

/**
 * 한 프로젝트의 이삿짐 목록. 변경 API가 돌려준 최신 목록·집계를 `apply`로 그대로 반영하고,
 * 화면에서 부피를 다시 더하지 않는다.
 */
export const useMovingInventoryStore = defineStore('moving-inventory', () => {
  const projectId = ref<number | null>(null)
  const inventory = ref<MovingInventory | null>(null)
  const status = ref<'idle' | 'loading' | 'ready' | 'error'>('idle')
  const errorCode = ref<string | null>(null)
  let request = 0

  async function load(id: number): Promise<void> {
    const current = ++request
    if (projectId.value !== id) inventory.value = null
    projectId.value = id
    status.value = 'loading'
    errorCode.value = null
    try {
      const result = await fetchMovingInventory(id)
      if (current !== request) return
      inventory.value = result
      status.value = 'ready'
    } catch (error) {
      if (current !== request) return
      errorCode.value = error instanceof ApiClientError ? error.code : 'UNKNOWN'
      status.value = 'error'
    }
  }

  /** 다른 프로젝트의 응답이 늦게 와도 지금 보는 목록을 덮지 않는다. */
  function apply(next: MovingInventory): void {
    if (next.projectId !== projectId.value) return
    request++
    inventory.value = next
    status.value = 'ready'
  }

  return { projectId, inventory, status, errorCode, load, apply }
})
