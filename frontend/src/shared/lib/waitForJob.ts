/** 서버의 비동기 작업(202 + 다시 묻기). 사진 가구 분석·평면도 인식이 같은 모양이다. */
export interface PolledJob {
  id: number
  status: 'PENDING' | 'PROCESSING' | 'DONE' | 'FAILED'
}

export interface WaitOptions<T extends PolledJob> {
  fetch: (jobId: number, signal?: AbortSignal) => Promise<T>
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

export class JobTimeoutError extends Error {
  constructor() {
    super('분석이 오래 걸려요. 잠시 후 다시 시도해 주세요.')
  }
}

const aborted = (signal: AbortSignal) => signal.reason ?? new DOMException('Aborted', 'AbortError')

const defaultSleep = (ms: number, signal?: AbortSignal) =>
  new Promise<void>((resolve, reject) => {
    // 이미 취소됐으면 abort 이벤트가 다시 오지 않으므로 바로 끝낸다.
    if (signal?.aborted) return reject(aborted(signal))
    const onAbort = () => {
      clearTimeout(timer)
      reject(aborted(signal!))
    }
    const timer = setTimeout(() => {
      signal?.removeEventListener('abort', onAbort)
      resolve()
    }, ms)
    signal?.addEventListener('abort', onAbort, { once: true })
  })

/**
 * 작업이 끝날 때까지 다시 묻는다. 처음엔 자주, 갈수록 드물게 묻는다(0.6초 → 최대 2초).
 * 보통 몇 초 안에 끝나므로 처음 간격이 짧아야 기다리는 느낌이 적고, 오래 걸리면 서버에 부담을 덜 준다.
 */
export async function waitForJob<T extends PolledJob>(
  first: T,
  options: WaitOptions<T>,
): Promise<T> {
  const {
    fetch,
    signal,
    firstDelay = 600,
    maxDelay = 2_000,
    timeout = 120_000,
    sleep = defaultSleep,
    now = Date.now,
  } = options
  const deadline = now() + timeout
  const check = () => {
    if (signal?.aborted) throw aborted(signal)
  }
  let scan = first
  let delay = firstDelay
  while (scan.status === 'PENDING' || scan.status === 'PROCESSING') {
    check()
    const left = deadline - now()
    if (left <= 0) throw new JobTimeoutError()
    // 남은 시간보다 오래 자지 않고, 깬 뒤 시간이 다 됐으면 더 묻지 않는다.
    await sleep(Math.min(delay, left), signal)
    check()
    if (now() >= deadline) throw new JobTimeoutError()
    // 시간 안에 보낸 질문의 답은 끝났으면 그대로 쓴다.
    scan = await fetch(scan.id, signal)
    check()
    delay = Math.min(maxDelay, Math.round(delay * 1.5))
  }
  return scan
}
