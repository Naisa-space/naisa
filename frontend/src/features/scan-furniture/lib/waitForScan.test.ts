import { describe, expect, it } from 'vitest'

import type { FurnitureScan } from '../api/furnitureScanApi'
import { ScanTimeoutError, waitForScan } from './waitForScan'

const scan = (status: FurnitureScan['status']): FurnitureScan => ({
  id: 7,
  status,
  spec: null,
  error: null,
  cached: false,
})

describe('waitForScan', () => {
  it('끝날 때까지 점점 드물게 다시 묻는다', async () => {
    const answers = [scan('PROCESSING'), scan('PROCESSING'), scan('PROCESSING'), scan('DONE')]
    const delays: number[] = []
    const result = await waitForScan(scan('PENDING'), {
      fetch: async () => answers.shift()!,
      sleep: async (ms) => void delays.push(ms),
    })
    expect(result.status).toBe('DONE')
    expect(delays).toEqual([600, 900, 1350, 2000])
  })

  it('처음부터 끝난 작업(같은 사진의 이전 결과)은 묻지 않는다', async () => {
    let calls = 0
    const result = await waitForScan(scan('DONE'), {
      fetch: async () => (calls++, scan('DONE')),
      sleep: async () => undefined,
    })
    expect(result.status).toBe('DONE')
    expect(calls).toBe(0)
  })

  it('정한 시간이 지나면 그만 묻고, 시간을 넘겨 묻지 않는다', async () => {
    let time = 0
    const asked: number[] = []
    await expect(
      waitForScan(scan('PENDING'), {
        fetch: async () => (asked.push(time), scan('PROCESSING')),
        sleep: async (ms) => void (time += ms),
        now: () => time,
        timeout: 5_000,
      }),
    ).rejects.toBeInstanceOf(ScanTimeoutError)
    expect(time).toBe(5_000)
    expect(asked.every((at) => at < 5_000)).toBe(true)
  })

  it('이미 닫힌 화면이면 묻지 않고 바로 멈춘다', async () => {
    const controller = new AbortController()
    controller.abort()
    let calls = 0
    await expect(
      waitForScan(scan('PENDING'), {
        fetch: async () => (calls++, scan('PROCESSING')),
        signal: controller.signal,
      }),
    ).rejects.toBeTruthy()
    expect(calls).toBe(0)
  })

  it('화면을 닫으면 기다리기를 멈춘다', async () => {
    const controller = new AbortController()
    const waiting = waitForScan(scan('PENDING'), {
      fetch: async () => scan('PROCESSING'),
      signal: controller.signal,
    })
    controller.abort()
    await expect(waiting).rejects.toBeTruthy()
  })
})
