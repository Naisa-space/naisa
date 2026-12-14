import { ApiClientError } from '@/shared/api'

import { fetchSharedWorkspace, type WorkspaceRole } from '../api/sharedWorkspaceApi'
import {
  type EditEvent,
  openWorkspaceSocket,
  type OpenSocket,
  type Participant,
  type ServerMessage,
  type WorkspaceSocket,
} from '../api/workspaceSocket'
import { appendOperations, applyOperations, diffPages, type EditOperation } from '../lib/operations'
import type { Page } from './types'

/** login: 로그인이 풀림, denied: 권한이 없어졌거나 지워짐. 둘 다 스스로 다시 연결하지 않는다. */
export type ConnectionState = 'connecting' | 'online' | 'offline' | 'login' | 'denied'

export interface SyncHandlers {
  /** 서버 상태에 아직 확인받지 못한 내 편집을 얹은 결과 */
  pages(pages: Page[]): void
  /** 다른 사람이 바꾼 내용. pages로 화면에 반영한 뒤에 알린다. */
  remote(operations: readonly EditOperation[]): void
  state(state: ConnectionState): void
  role(role: WorkspaceRole): void
  /** 저장된 워크스페이스 이름. 연결할 때와 누군가 이름을 바꿨을 때 알린다. */
  name(name: string): void
  participants(participants: Participant[], connectionId: string): void
  /** 서버에 저장되지 않은 편집이 있는지 */
  pending(pending: boolean): void
  /** 서버가 받지 않아 되돌린 편집이 있을 때 */
  rejected(): void
}

/** 끌어서 옮길 때처럼 이어지는 편집은 이 간격으로 모아 보낸다. 첫 편집은 기다리지 않는다. */
const SEND_INTERVAL = 50
/** 로그인은 30분 동안 요청이 없으면 풀린다. WebSocket 메시지는 요청으로 세지 않는다. */
const KEEP_LOGIN_INTERVAL = 10 * 60 * 1000
const MAX_OPERATIONS = 1_000
/** 서버가 한 번에 받는 크기(262,144자)보다 작게 나눠 보낸다. */
const MAX_LENGTH = 150_000
const RETRY_DELAYS = [500, 1_000, 2_000, 4_000, 8_000]
const CLOSE_LOGGED_OUT = 1008
const CLOSE_ACCESS_LOST = 4403
const CLOSE_UNREADABLE = [1007, 1009]
/**
 * 서버는 편집 ID를 30일 동안 기억해 같은 편집을 두 번 반영하지 않는다.
 * 그보다 넉넉히 짧은 기간이 지나도록 답을 못 받은 편집은 다시 보내지 않고 되돌린다.
 */
const RESEND_LIMIT = 7 * 24 * 60 * 60 * 1000

/** 오류로 봐서 다시 연결해도 되는지 확인한다. */
async function checkAccess(workspaceId: string): Promise<'retry' | 'login' | 'denied'> {
  try {
    await fetchSharedWorkspace(workspaceId)
    return 'retry'
  } catch (error) {
    const status = error instanceof ApiClientError ? error.status : undefined
    if (status === 401) return 'login'
    return status === 403 || status === 404 ? 'denied' : 'retry'
  }
}

/**
 * 워크스페이스 하나의 공동 편집 연결.
 * 내 편집은 바로 화면에 보이고 서버가 정한 순서로 확정된다. 같은 속성을 동시에 고치면 서버에 나중에 도착한 값이 남는다.
 */
export function createSyncSession(
  workspaceId: string,
  handlers: SyncHandlers,
  openSocket: OpenSocket = openWorkspaceSocket,
) {
  let socket: WorkspaceSocket | undefined
  let sessionSubject: string | undefined
  let online = false
  let closed = false
  let confirmed: Page[] = []
  let connectionId = ''
  let lookingAt = ''
  /**
   * 바꿔 저장한 이름. 서버가 이 이름을 모두에게 알렸다는 project를 받을 때까지 남겨,
   * 끊긴 동안 바꿨거나 보낸 알림이 끊기며 사라졌으면 다시 연결한 뒤 다시 알린다.
   */
  let renamedTo: string | undefined
  let queue: EditOperation[] = []
  /** 보냈지만 확인받지 못한 편집. 다시 연결하면 같은 ID로 다시 보내 한 번만 반영된다. */
  let sent: EditEvent[] = []
  /** 편집마다 처음 보낸 시각. 컴퓨터가 잠든 시간도 세도록 Date.now()를 쓴다. */
  const sentAt = new Map<string, number>()
  let lastSentAt = -SEND_INTERVAL
  let failures = 0
  let sendTimer: ReturnType<typeof setTimeout> | undefined
  let retryTimer: ReturnType<typeof setTimeout> | undefined

  const hasPending = () => sent.length > 0 || queue.length > 0
  const show = () =>
    handlers.pages(
      applyOperations(confirmed, [...sent.flatMap(({ operations }) => operations), ...queue]),
    )

  /** 확인을 기다리는 동안 생긴 편집은 모았다가 한 번에 보낸다. */
  function sendQueue(force = false) {
    clearTimeout(sendTimer)
    sendTimer = undefined
    if (!online) return
    while (queue.length && (force || !sent.length)) {
      let count = 0
      let length = 0
      while (count < Math.min(queue.length, MAX_OPERATIONS)) {
        length += JSON.stringify(queue[count]).length
        if (count && length > MAX_LENGTH) break
        count++
      }
      const event = { eventId: crypto.randomUUID(), operations: queue.slice(0, count) }
      queue = queue.slice(count)
      sent.push(event)
      sentAt.set(event.eventId, Date.now())
      lastSentAt = performance.now()
      socket?.send({ type: 'edit', ...event })
    }
  }

  /** @returns 내가 보낸 편집이었는지. 화면을 고친 뒤 pending을 알려야 한다. */
  function settle(eventId: string): boolean {
    const before = sent.length
    sent = sent.filter((event) => event.eventId !== eventId)
    if (sent.length === before) return false
    sentAt.delete(eventId)
    sendQueue()
    return true
  }

  /**
   * 끊긴 동안 바뀐 내용에서 답을 못 받은 내 편집이 건드린 부분을 뺀다.
   * 그 편집이 저장됐는지는 아직 알 수 없고, 다시 보내면 결국 내 값이 남는다.
   */
  function othersChanges(operations: EditOperation[]): EditOperation[] {
    const mine = sent.flatMap((event) => event.operations)
    const key = ({ target, pageId, id }: EditOperation) => `${target}/${pageId}/${id ?? ''}`
    const touched = new Map<string, Set<string> | 'all'>()
    for (const operation of mine) {
      if (operation.type !== 'set') touched.set(key(operation), 'all')
      else if (touched.get(key(operation)) !== 'all') {
        const keys = (touched.get(key(operation)) as Set<string> | undefined) ?? new Set()
        Object.keys(operation.value).forEach((name) => keys.add(name))
        touched.set(key(operation), keys)
      }
    }
    return operations.flatMap((operation): EditOperation[] => {
      const keys = touched.get(key(operation))
      if (!keys) return [operation]
      if (keys === 'all' || operation.type !== 'set') return []
      const value = Object.fromEntries(
        Object.entries(operation.value).filter(([name]) => !keys.has(name)),
      )
      return Object.keys(value).length ? [{ ...operation, value }] : []
    })
  }

  /** 서버 상태가 내 편집의 값과 다른 속성. 내 편집 뒤에 다른 사람이 바꾼 것이다. */
  function laterChanges(operations: readonly EditOperation[]): EditOperation[] {
    return operations.flatMap((operation): EditOperation[] => {
      if (operation.type !== 'set') return []
      const page = confirmed.find(({ id }) => id === operation.pageId)
      const item = (
        operation.target === 'page'
          ? page
          : page?.[operation.target === 'room' ? 'rooms' : 'furniture'].find(
              ({ id }) => id === operation.id,
            )
      ) as Record<string, unknown> | undefined
      if (!item) return []
      const value = Object.fromEntries(
        Object.keys(operation.value)
          .filter(
            (key) => JSON.stringify(item[key] ?? null) !== JSON.stringify(operation.value[key]),
          )
          .map((key) => [key, item[key] ?? null]),
      )
      return Object.keys(value).length ? [{ ...operation, value }] : []
    })
  }

  function receive(message: ServerMessage) {
    switch (message.type) {
      case 'init': {
        // 보기 전용이 됐거나 너무 오래 답을 못 받은 편집은 다시 보내지 않는다.
        const expired = sent.some(
          ({ eventId }) => Date.now() - (sentAt.get(eventId) ?? Date.now()) > RESEND_LIMIT,
        )
        const dropped = hasPending() && (message.role === 'VIEWER' || expired)
        if (dropped) {
          sent = []
          queue = []
          sentAt.clear()
        }
        // 끊긴 동안 다른 사람이 바꾼 내용
        const missed = confirmed.length ? othersChanges(diffPages(confirmed, message.pages)) : []
        confirmed = message.pages
        connectionId = message.connectionId
        online = true
        failures = 0
        handlers.role(message.role)
        handlers.name(message.name)
        show()
        if (dropped) {
          handlers.rejected()
          handlers.pending(false)
        }
        handlers.remote(missed)
        // 연결을 알리면 새 편집이 바로 나갈 수 있어 이전에 보낸 편집부터 다시 보낸다.
        for (const event of sent) socket?.send({ type: 'edit', ...event })
        sendQueue()
        handlers.state('online')
        if (lookingAt) socket?.send({ type: 'look', pageId: lookingAt })
        if (renamedTo !== undefined) socket?.send({ type: 'renamed' })
        break
      }
      case 'edit': {
        confirmed = applyOperations(confirmed, message.operations)
        const mine = settle(message.eventId)
        show()
        if (mine) handlers.pending(hasPending())
        else handlers.remote(message.operations)
        break
      }
      case 'ack': {
        // 다시 보낸 편집이 이미 저장돼 있었다. 다시 연결할 때 받은 상태에 들어 있다.
        const event = sent.find(({ eventId }) => eventId === message.eventId)
        if (!event || !settle(message.eventId)) break
        show()
        // 다시 연결할 때는 이 편집이 건드린 속성을 다른 사람의 변경에서 뺐다.
        // 저장된 뒤에 다른 사람이 바꾼 값이 남아 있으면 이제 알린다.
        handlers.remote(laterChanges(event.operations))
        handlers.pending(hasPending())
        break
      }
      case 'reject':
        if (sent.some(({ eventId }) => eventId === message.eventId)) {
          // 기다리던 편집이 거절된 편집에 기댈 수 있어(복원 중 페이지 넣기와 지우기 등) 함께 버린다.
          queue = []
          settle(message.eventId)
          show()
          handlers.rejected()
          handlers.pending(hasPending())
        }
        break
      case 'participants':
        handlers.participants(message.participants, connectionId)
        break
      case 'project':
        if (message.name === renamedTo) renamedTo = undefined
        handlers.name(message.name)
        break
    }
  }

  /** 서버는 저장된 이름을 읽어 알리므로 여러 번 보내도 이름이 바뀌지 않는다. */
  function announceRename(name: string) {
    renamedTo = name
    if (online) socket?.send({ type: 'renamed' })
  }

  function stop(state: 'login' | 'denied') {
    handlers.participants([], '')
    handlers.state(state)
  }

  function authenticate(subject: string): boolean {
    if (sessionSubject === undefined) {
      sessionSubject = subject
      return true
    }
    if (sessionSubject === subject) return true

    sessionSubject = subject
    sent = []
    queue = []
    sentAt.clear()
    confirmed = []
    online = false
    handlers.pages([])
    handlers.participants([], '')
    handlers.pending(false)
    handlers.rejected()
    return true
  }

  async function lost(code: number) {
    const wasOnline = online
    online = false
    socket = undefined
    if (closed) return
    if (code === CLOSE_LOGGED_OUT) return stop('login')
    if (CLOSE_UNREADABLE.includes(code) && sent.length) {
      sent = []
      sentAt.clear()
      show()
      handlers.rejected()
      handlers.pending(hasPending())
    }
    handlers.state('offline')
    handlers.participants([], '')
    // 연결 자체가 거절되면 브라우저가 이유를 알려 주지 않는다.
    if (!wasOnline || code === CLOSE_ACCESS_LOST) {
      const access = await checkAccess(workspaceId)
      if (closed || socket) return
      if (access !== 'retry') return stop(access)
    }
    const delay = RETRY_DELAYS[Math.min(failures++, RETRY_DELAYS.length - 1)]!
    // 서버가 다시 켜졌을 때 모두 한꺼번에 몰리지 않게 한다.
    retryTimer = setTimeout(connect, delay * (0.5 + Math.random() / 2))
  }

  function connect() {
    clearTimeout(retryTimer)
    if (closed || socket) return
    socket = openSocket(workspaceId, {
      authenticated: authenticate,
      message: receive,
      closed: (code) => void lost(code),
    })
  }

  const keepLogin = setInterval(() => {
    if (online) void fetchSharedWorkspace(workspaceId).catch(() => undefined)
  }, KEEP_LOGIN_INTERVAL)

  function end() {
    closed = true
    online = false
    clearInterval(keepLogin)
    clearTimeout(sendTimer)
    clearTimeout(retryTimer)
    socket?.close()
  }

  handlers.state('connecting')
  connect()

  return {
    push(operations: readonly EditOperation[]) {
      if (!operations.length) return
      queue = appendOperations(queue, operations)
      handlers.pending(true)
      const wait = lastSentAt + SEND_INTERVAL - performance.now()
      // 타이머를 쓰면 3D 화면을 다시 그린 뒤에야 보내진다.
      if (wait <= 0) sendQueue()
      else sendTimer ??= setTimeout(sendQueue, wait)
    },
    look(pageId: string) {
      if (pageId === lookingAt) return
      lookingAt = pageId
      if (online) socket?.send({ type: 'look', pageId })
    },
    /** 이름을 바꿔 저장했다고 알린다. 다른 사람 화면의 이름도 서버에 저장된 이름으로 바뀐다. */
    renamed: announceRename,
    /** 기다리던 편집을 바로 보낸다. */
    flush: () => sendQueue(true),
    /** 기다리지 않고 지금 다시 연결한다. */
    reconnect: connect,
    close() {
      sendQueue(true)
      end()
    },
  }
}
export type SyncSession = ReturnType<typeof createSyncSession>
