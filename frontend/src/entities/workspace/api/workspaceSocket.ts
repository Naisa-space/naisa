import { env } from '@/shared/config'
import { ensureAccessToken, getAccessTokenSubject } from '@/shared/api'
import { ApiClientError } from '@/shared/api'

import type { EditOperation } from '../lib/operations'
import type { Page } from '../model/types'
import type { WorkspaceRole } from './sharedWorkspaceApi'

/** 같은 사람이 두 탭으로 열면 연결도 둘이다. */
export interface Participant {
  connectionId: string
  userId: number
  displayName: string
  pageId: string | null
}

export interface EditEvent {
  eventId: string
  operations: EditOperation[]
}

/** renamed: 이름을 바꿔 저장했다. 서버가 저장된 이름을 읽어 모두에게 project로 알린다. */
export type ClientMessage =
  | ({ type: 'edit' } & EditEvent)
  | { type: 'look'; pageId: string }
  | { type: 'renamed' }
  | { type: 'ping' }

export type ServerMessage =
  | {
      type: 'init'
      connectionId: string
      seq: number
      role: WorkspaceRole
      pages: Page[]
      /** 워크스페이스 이름. 끊긴 동안 바뀌었어도 다시 연결하면 맞춘다. */
      name: string
    }
  | ({ type: 'edit'; seq: number } & EditEvent)
  | { type: 'ack'; eventId: string }
  | { type: 'reject'; eventId: string; message: string }
  | { type: 'participants'; participants: Participant[] }
  | { type: 'project'; name: string }
  | { type: 'pong' }

export interface SocketHandlers {
  /** 재연결에 사용할 인증 주체가 이 세션의 보류 편집을 소유하는지 확인한다. */
  authenticated(subject: string): boolean
  message(message: ServerMessage): void
  /** 연결에 실패했거나 끊겼을 때 한 번만 부른다. */
  closed(code: number): void
}

export interface WorkspaceSocket {
  send(message: ClientMessage): void
  close(): void
}
export type OpenSocket = (workspaceId: string, handlers: SocketHandlers) => WorkspaceSocket

const PING_INTERVAL = 20_000
const PONG_TIMEOUT = 10_000

export const openWorkspaceSocket: OpenSocket = (workspaceId, handlers) => {
  let done = false
  let socket: WebSocket | undefined
  const pending: ClientMessage[] = []
  let deadline: ReturnType<typeof setTimeout> | undefined

  const finish = (code: number) => {
    if (done) return
    done = true
    clearInterval(heartbeat)
    clearTimeout(deadline)
    socket?.close()
    handlers.closed(code)
  }
  const send = (message: ClientMessage) => {
    if (socket?.readyState === WebSocket.OPEN) socket.send(JSON.stringify(message))
    else if (!done) pending.push(message)
  }
  const heartbeat = setInterval(() => {
    if (socket?.readyState !== WebSocket.OPEN) return
    send({ type: 'ping' })
    // 네트워크가 조용히 끊기면 close 이벤트가 늦게 오므로 응답으로 확인한다.
    clearTimeout(deadline)
    deadline = setTimeout(() => finish(1006), PONG_TIMEOUT)
  }, PING_INTERVAL)

  void ensureAccessToken()
    .then((token) => {
      if (done) return
      const subject = getAccessTokenSubject()
      if (!subject || !handlers.authenticated(subject)) {
        finish(1008)
        return
      }
      const url = new URL(`${env.apiBaseUrl}/workspaces/${workspaceId}/socket`, window.location.href)
      url.protocol = url.protocol.replace('http', 'ws')
      socket = new WebSocket(url, ['naisa', `naisa.jwt.${token}`])
      socket.onopen = () => pending.splice(0).forEach(send)
      socket.onmessage = ({ data }: MessageEvent<string>) => {
        if (done) return
        clearTimeout(deadline)
        handlers.message(JSON.parse(data) as ServerMessage)
      }
      socket.onclose = ({ code }) => finish(code)
    })
    .catch((error: unknown) => {
      finish(error instanceof ApiClientError && error.status === 401 ? 1008 : 1006)
    })

  return {
    send,
    close() {
      done = true
      clearInterval(heartbeat)
      clearTimeout(deadline)
      socket?.close()
    },
  }
}
