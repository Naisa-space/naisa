import { describe, expect, it } from 'vitest'

import { createChatTaskGate } from './chatTask'

describe('chat task gate', () => {
  it('blocks a duplicate task before the first request completes', () => {
    const gate = createChatTaskGate()
    const first = gate.begin(1)

    expect(first).toBeDefined()
    expect(gate.begin(1)).toBeUndefined()
    expect(gate.busy()).toBe(true)
  })

  it('invalidates a cancelled task and ignores its late completion', () => {
    const gate = createChatTaskGate()
    const oldTask = gate.begin(1)!
    gate.cancel()
    const currentTask = gate.begin(2)!

    expect(oldTask.controller.signal.aborted).toBe(true)
    expect(gate.current(oldTask)).toBe(false)
    expect(gate.finish(oldTask)).toBe(false)
    expect(gate.current(currentTask)).toBe(true)
  })
})
