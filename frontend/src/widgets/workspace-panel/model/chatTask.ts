export interface ChatTask {
  id: number
  projectId: number
  controller: AbortController
}

export function createChatTaskGate() {
  let sequence = 0
  let active: ChatTask | undefined

  return {
    begin(projectId: number): ChatTask | undefined {
      if (active) return undefined
      active = { id: ++sequence, projectId, controller: new AbortController() }
      return active
    },
    current(task: ChatTask): boolean {
      return active === task && !task.controller.signal.aborted
    },
    cancel(): void {
      active?.controller.abort()
      active = undefined
    },
    finish(task: ChatTask): boolean {
      if (active !== task) return false
      active = undefined
      return true
    },
    busy(): boolean {
      return active !== undefined
    },
  }
}
