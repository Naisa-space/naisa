import type { FurnitureScan } from '../api/furnitureScanApi'

export interface WaitOptions {
  fetch: (scanId: number) => Promise<FurnitureScan>
  signal?: AbortSignal
  /** 처음 기다리는 시간. 다시 물을 때마다 늘려 최대 maxDelay까지 간다. */
  firstDelay?: number
  maxDelay?: number
  /** 이만큼 지나도 끝나지 않으면 그만 묻는다. 서버도 오래 멈춘 작업을 실패로 정리한다. */
  timeout?: number
  /** 테스트에서 바꾼다. */
  sleep?: (ms: number, signal?: AbortSignal) => Promise<void>
  now?: () => number
}

export class ScanTimeoutError extends Error {
  constructor() {
    super('분석이 오래 걸려요. 잠시 후 다시 시도해 주세요.')
  }
}

const defaultSleep = (ms: number, signal?: AbortSignal) =>
  new Promise<void>((resolve, reject) => {
    const timer = setTimeout(resolve, ms)
    signal?.addEventListener(
      'abort',
      () => {
        clearTimeout(timer)
        reject(signal.reason ?? new DOMException('Aborted', 'AbortError'))
      },
      { once: true },
    )
  })

/**
 * 작업이 끝날 때까지 다시 묻는다. 처음엔 자주, 갈수록 드물게 묻는다(0.6초 → 최대 2초).
 * 보통 몇 초 안에 끝나므로 처음 간격이 짧아야 기다리는 느낌이 적고, 오래 걸리면 서버에 부담을 덜 준다.
 */
export async function waitForScan(
  first: FurnitureScan,
  options: WaitOptions,
): Promise<FurnitureScan> {
  const {
    fetch,
    signal,
    firstDelay = 600,
    maxDelay = 2_000,
    timeout = 120_000,
    sleep = defaultSleep,
    now = Date.now,
  } = options
  const started = now()
  let scan = first
  let delay = firstDelay
  while (scan.status === 'PENDING' || scan.status === 'PROCESSING') {
    if (now() - started > timeout) throw new ScanTimeoutError()
    await sleep(delay, signal)
    scan = await fetch(scan.id)
    delay = Math.min(maxDelay, Math.round(delay * 1.5))
  }
  return scan
}
