import { ApiClientError, createSseParser, ensureAccessToken } from '@/shared/api'
import { env } from '@/shared/config'

import type { ServiceNotification } from '../model/types'

interface StreamHandlers {
  signal: AbortSignal
  /** 구독이 시작됐다. 이때 목록을 다시 읽어야 연결이 끊긴 동안의 알림을 놓치지 않는다. */
  onReady: () => void
  onNotification: (notification: ServiceNotification) => void
}

const connect = async (signal: AbortSignal, forceRefresh: boolean) =>
  fetch(`${env.apiBaseUrl}/notifications/stream`, {
    credentials: 'include',
    signal,
    headers: { Accept: 'text/event-stream', Authorization: `Bearer ${await ensureAccessToken(forceRefresh)}` },
  })

/** 새 알림을 실시간으로 받는다. 서버가 연결을 닫으면 끝나고, 연결하지 못하면 오류를 던진다. 재연결은 부르는 쪽이 한다. */
export async function streamNotifications({ signal, onReady, onNotification }: StreamHandlers): Promise<void> {
  let response = await connect(signal, false)
  if (response.status === 401) response = await connect(signal, true)
  if (!response.ok || !response.body) {
    throw new ApiClientError('NOTIFICATION_STREAM', '실시간 알림에 연결하지 못했어요.', response.status)
  }
  const parser = createSseParser(({ event, data }) => {
    if (event === 'ready') onReady()
    else if (event === 'notification') onNotification(JSON.parse(data) as ServiceNotification)
  })
  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  for (let chunk = await reader.read(); !chunk.done; chunk = await reader.read()) {
    parser.push(decoder.decode(chunk.value, { stream: true }))
  }
}
