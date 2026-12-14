import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { ApiClientError } from '@/shared/api'

import { fetchSharedWorkspace, type WorkspaceRole } from '../api/sharedWorkspaceApi'
import type { ClientMessage, OpenSocket, ServerMessage } from '../api/workspaceSocket'
import { applyOperations, diffPages, type EditOperation } from '../lib/operations'
import { createPage } from './page'
import { createSyncSession } from './syncSession'
import type { Page } from './types'

vi.mock('../api/sharedWorkspaceApi', () => ({ fetchSharedWorkspace: vi.fn() }))

/** 실제 서버처럼 순서를 정하고 같은 편집은 한 번만 반영한다. 메시지는 10ms 늦게 도착한다. */
function createServer(initial: Page[]) {
  let pages = initial
  let seq = 0
  const seen = new Set<string>()
  const clients = new Map<
    string,
    { deliver(message: ServerMessage): void; drop(code: number): void }
  >()
  const server = {
    role: 'OWNER' as WorkspaceRole,
    /** 답만 잃어버린 상황을 만든다. */
    mute: false,
    up: true,
    get pages() {
      return pages
    },
    dropAll: (code = 1006) => [...clients.values()].forEach((client) => client.drop(code)),
    open: ((_, handlers) => {
      const connectionId = crypto.randomUUID()
      let open = true
      let lost = false
      const deliver = (message: ServerMessage) =>
        setTimeout(() => open && !server.mute && handlers.message(structuredClone(message)), 10)
      const drop = (code: number) => {
        if (!open) return
        open = false
        lost = true
        clients.delete(connectionId)
        handlers.closed(code)
      }
      setTimeout(() => {
        if (!server.up) return drop(1006)
        clients.set(connectionId, { deliver, drop })
        deliver({ type: 'init', connectionId, seq, role: server.role, pages, name: '성수동 집' })
      }, 10)
      const receive = (message: ClientMessage) => {
        if (message.type !== 'edit') return
        if (seen.has(message.eventId)) return deliver({ type: 'ack', eventId: message.eventId })
        if (JSON.stringify(message).includes('잘못된 값'))
          return deliver({ type: 'reject', eventId: message.eventId, message: '' })
        seen.add(message.eventId)
        pages = applyOperations(pages, message.operations)
        seq++
        clients.forEach((client) => client.deliver({ ...message, seq }))
      }
      return {
        // 정상으로 닫으면 먼저 보낸 메시지는 도착한다.
        send: (message) => void setTimeout(() => !lost && receive(structuredClone(message)), 10),
        close: () => {
          open = false
          clients.delete(connectionId)
        },
      }
    }) satisfies OpenSocket,
  }
  return server
}

function join(server: ReturnType<typeof createServer>) {
  const client = {
    pages: [] as Page[],
    states: [] as string[],
    pending: false,
    rejected: 0,
    remote: [] as EditOperation[],
    edit(change: (page: Page) => Page) {
      const next = client.pages.map((page, index) => (index ? page : change(page)))
      const operations: EditOperation[] = diffPages(client.pages, next)
      client.pages = next
      session.push(operations)
    },
    close: () => session.close(),
  }
  const session = createSyncSession(
    '1',
    {
      pages: (pages) => (client.pages = pages),
      remote: (operations) => client.remote.push(...operations),
      state: (state) => client.states.push(state),
      role: () => undefined,
      name: () => undefined,
      participants: () => undefined,
      pending: (pending) => (client.pending = pending),
      rejected: () => client.rejected++,
    },
    server.open,
  )
  return client
}
const settle = () => vi.advanceTimersByTimeAsync(2_000)

beforeEach(() => {
  vi.useFakeTimers()
  vi.mocked(fetchSharedWorkspace).mockRejectedValue(new ApiClientError('NETWORK_ERROR', ''))
})
afterEach(() => vi.useRealTimers())

describe('공동 편집', () => {
  it('이름은 연결할 때와 알림을 받을 때 맞추고, 바꾼 이름은 서버가 알릴 때까지 다시 연결할 때마다 알린다', async () => {
    const socketHandlers: Parameters<OpenSocket>[1][] = []
    const sent: ClientMessage[] = []
    const names: string[] = []
    const session = createSyncSession(
      '1',
      {
        pages: () => undefined,
        remote: () => undefined,
        state: () => undefined,
        role: () => undefined,
        name: (name) => names.push(name),
        participants: () => undefined,
        pending: () => undefined,
        rejected: () => undefined,
      },
      (_, handlers) => {
        socketHandlers.push(handlers)
        return { send: (message) => sent.push(message), close: () => undefined }
      },
    )
    const init = (index: number, name: string) => {
      socketHandlers[index]!.authenticated('account-a')
      socketHandlers[index]!.message({
        type: 'init',
        connectionId: String(index),
        seq: 0,
        role: 'OWNER',
        pages: [],
        name,
      })
    }
    init(0, '성수동 집')
    socketHandlers[0]!.message({ type: 'project', name: '망원동 집' })
    expect(names).toEqual(['성수동 집', '망원동 집'])

    const notices = () => sent.filter(({ type }) => type === 'renamed').length

    // 끊긴 동안 바꾼 이름은 다시 연결한 뒤 알린다.
    socketHandlers[0]!.closed(1006)
    session.renamed('합정동 집')
    expect(notices()).toBe(0)
    await vi.advanceTimersByTimeAsync(20_000)
    init(1, '합정동 집')
    expect(names.at(-1)).toBe('합정동 집')
    expect(notices()).toBe(1)

    // 보낸 알림이 끊기며 사라졌으면 서버의 project를 받지 못했으니 다시 알린다.
    socketHandlers[1]!.closed(1006)
    await vi.advanceTimersByTimeAsync(20_000)
    init(2, '합정동 집')
    expect(notices()).toBe(2)

    // 서버가 그 이름을 알리면 더는 다시 보내지 않는다.
    socketHandlers[2]!.message({ type: 'project', name: '합정동 집' })
    socketHandlers[2]!.closed(1006)
    await vi.advanceTimersByTimeAsync(20_000)
    init(3, '합정동 집')
    expect(notices()).toBe(2)
    session.close()
  })

  it('다른 계정으로 재연결하기 전에 이전 계정의 편집을 버린다', async () => {
    const page = createPage('account-a')
    const socketHandlers: Parameters<OpenSocket>[1][] = []
    const sent: ClientMessage[] = []
    const shown: Page[][] = []
    let rejected = 0
    const session = createSyncSession(
      '1',
      {
        pages: (pages) => shown.push(pages),
        remote: () => undefined,
        state: () => undefined,
        role: () => undefined,
        name: () => undefined,
        participants: () => undefined,
        pending: () => undefined,
        rejected: () => rejected++,
      },
      (_, handlers) => {
        socketHandlers.push(handlers)
        return { send: (message) => sent.push(message), close: () => undefined }
      },
    )
    socketHandlers[0]!.authenticated('account-a')
    socketHandlers[0]!.message({
      type: 'init',
      name: '성수동 집',
      connectionId: 'a',
      seq: 0,
      role: 'OWNER',
      pages: [page],
    })
    session.push(diffPages([page], [{ ...page, wallpaper: 'sky' }]))
    expect(sent.filter(({ type }) => type === 'edit')).toHaveLength(1)

    socketHandlers[0]!.closed(1006)
    await vi.advanceTimersByTimeAsync(20_000)
    expect(socketHandlers).toHaveLength(2)
    socketHandlers[1]!.authenticated('account-b')
    expect(shown.at(-1)).toEqual([])
    expect(rejected).toBe(1)

    socketHandlers[1]!.message({
      type: 'init',
      name: '성수동 집',
      connectionId: 'b',
      seq: 0,
      role: 'EDITOR',
      pages: [page],
    })
    expect(sent.filter(({ type }) => type === 'edit')).toHaveLength(1)
    session.close()
  })

  it('서로 다른 속성을 동시에 바꾸면 둘 다 남는다', async () => {
    const server = createServer([createPage('페이지 1')])
    const [a, b] = [join(server), join(server)]
    await settle()
    a.edit((page) => ({ ...page, wallpaper: 'sky' }))
    b.edit((page) => ({ ...page, name: '하늘색 안' }))
    await settle()
    expect(a.pages[0]).toMatchObject({ wallpaper: 'sky', name: '하늘색 안' })
    expect(b.pages).toEqual(a.pages)
    expect(server.pages).toEqual(a.pages)
    expect(a.pending).toBe(false)
  })

  it('같은 속성을 동시에 바꾸면 모두 같은 값으로 맞춰진다', async () => {
    const server = createServer([createPage('페이지 1')])
    const [a, b] = [join(server), join(server)]
    await settle()
    a.edit((page) => ({ ...page, wallpaper: 'sky' }))
    await vi.advanceTimersByTimeAsync(5)
    b.edit((page) => ({ ...page, wallpaper: 'sand' }))
    await settle()
    expect(a.pages[0]!.wallpaper).toBe('sand')
    expect(b.pages).toEqual(a.pages)
  })

  it('확인을 기다리는 내 편집은 다른 사람의 변경이 와도 화면에서 되돌아가지 않는다', async () => {
    const server = createServer([createPage('페이지 1')])
    const [a, b] = [join(server), join(server)]
    await settle()
    b.edit((page) => ({ ...page, wallpaper: 'sand' }))
    await vi.advanceTimersByTimeAsync(55)
    a.edit((page) => ({ ...page, wallpaper: 'sky' }))
    await vi.advanceTimersByTimeAsync(20)
    expect(a.pages[0]!.wallpaper).toBe('sky')
    await settle()
    expect(b.pages[0]!.wallpaper).toBe('sky')
  })

  it('끊긴 동안 고친 내용은 다시 연결한 뒤 보낸다', async () => {
    const server = createServer([createPage('페이지 1')])
    const [a, b] = [join(server), join(server)]
    await settle()
    server.up = false
    server.dropAll()
    a.edit((page) => ({ ...page, name: '오프라인 편집' }))
    await settle()
    expect(a.states.at(-1)).toBe('offline')
    expect(a.pending).toBe(true)
    server.up = true
    await vi.advanceTimersByTimeAsync(20_000)
    expect(a.states.at(-1)).toBe('online')
    expect(b.pages[0]!.name).toBe('오프라인 편집')
    expect(a.pending).toBe(false)
  })

  it('저장된 뒤 답을 못 받고 끊겨도 그사이의 다른 편집을 덮지 않는다', async () => {
    const server = createServer([createPage('페이지 1')])
    const a = join(server)
    await settle()
    server.mute = true
    a.edit((page) => ({ ...page, wallpaper: 'sky' }))
    await vi.advanceTimersByTimeAsync(200)
    expect(server.pages[0]!.wallpaper).toBe('sky')
    server.mute = false
    const b = join(server)
    await vi.advanceTimersByTimeAsync(100)
    b.edit((page) => ({ ...page, wallpaper: 'sand' }))
    await vi.advanceTimersByTimeAsync(200)
    server.dropAll()
    await vi.advanceTimersByTimeAsync(20_000)
    expect(server.pages[0]!.wallpaper).toBe('sand')
    expect(a.pages).toEqual(server.pages)
    expect(a.pending).toBe(false)
  })

  it('끊긴 동안 다른 사람이 바꾼 내용만 다시 연결할 때 알린다', async () => {
    const server = createServer([createPage('페이지 1')])
    const a = join(server)
    await settle()
    server.mute = true
    a.edit((page) => ({ ...page, name: '답을 못 받은 편집' }))
    await vi.advanceTimersByTimeAsync(200)
    server.mute = false
    const b = join(server)
    await vi.advanceTimersByTimeAsync(100)
    a.remote.length = 0
    server.mute = true
    b.edit((page) => ({ ...page, wallpaper: 'sand' }))
    await vi.advanceTimersByTimeAsync(200)
    server.mute = false
    server.dropAll()
    await vi.advanceTimersByTimeAsync(20_000)
    expect(a.remote).toEqual([
      { type: 'set', target: 'page', pageId: server.pages[0]!.id, value: { wallpaper: 'sand' } },
    ])
    expect(a.pages).toEqual(server.pages)
  })

  it('답을 못 받은 내 편집은 다시 연결할 때 다른 사람의 변경으로 보지 않는다', async () => {
    const server = createServer([createPage('페이지 1')])
    const a = join(server)
    await settle()
    a.edit((page) => ({ ...page, wallpaper: 'sand' }))
    await settle()
    a.edit((page) => ({ ...page, wallpaper: 'sky' }))
    // 서버에 닿기 전에 끊긴다.
    server.dropAll()
    await vi.advanceTimersByTimeAsync(20_000)
    expect(a.remote).toEqual([])
    expect(server.pages[0]!.wallpaper).toBe('sky')
  })

  it('다시 보낸 편집이 이미 저장돼 있었으면 그 뒤 다른 사람이 바꾼 값을 알린다', async () => {
    const server = createServer([createPage('페이지 1')])
    const a = join(server)
    await settle()
    a.edit((page) => ({ ...page, wallpaper: 'sand' }))
    await settle()
    // 서버에 저장됐지만 답만 잃는다.
    server.mute = true
    a.edit((page) => ({ ...page, wallpaper: 'sky' }))
    await vi.advanceTimersByTimeAsync(200)
    server.mute = false
    const b = join(server)
    await vi.advanceTimersByTimeAsync(100)
    server.mute = true
    b.edit((page) => ({ ...page, wallpaper: 'blush' }))
    await vi.advanceTimersByTimeAsync(200)
    server.mute = false
    a.remote.length = 0
    server.dropAll()
    await vi.advanceTimersByTimeAsync(20_000)
    expect(server.pages[0]!.wallpaper).toBe('blush')
    expect(a.pages).toEqual(server.pages)
    expect(a.remote).toEqual([
      { type: 'set', target: 'page', pageId: server.pages[0]!.id, value: { wallpaper: 'blush' } },
    ])
  })

  it('서버가 받지 않은 편집은 되돌리고 알린다', async () => {
    const server = createServer([createPage('페이지 1')])
    const a = join(server)
    await settle()
    a.edit((page) => ({ ...page, name: '잘못된 값' }))
    await settle()
    expect(a.pages[0]!.name).toBe('페이지 1')
    expect(a.rejected).toBe(1)
    expect(a.pending).toBe(false)
  })

  it('거절된 편집 뒤에 기다리던 편집은 그 편집에 기댈 수 있어 보내지 않는다', async () => {
    const server = createServer([createPage('페이지 1')])
    const a = join(server)
    await settle()
    a.edit((page) => ({ ...page, name: '잘못된 값' }))
    a.edit((page) => ({ ...page, wallpaper: 'sky' }))
    await settle()
    expect(server.pages[0]!.wallpaper).toBe('ivory')
    expect(a.pages).toEqual(server.pages)
    expect(a.rejected).toBe(1)
    expect(a.pending).toBe(false)
  })

  it('서버가 편집 ID를 잊을 만큼 오래 답을 못 받은 편집은 다시 보내지 않고 되돌린다', async () => {
    const server = createServer([createPage('페이지 1')])
    const a = join(server)
    await settle()
    a.edit((page) => ({ ...page, name: '오래된 편집' }))
    server.up = false
    server.dropAll()
    await settle()
    vi.setSystemTime(Date.now() + 8 * 24 * 60 * 60 * 1000)
    server.up = true
    await vi.advanceTimersByTimeAsync(20_000)
    expect(a.states.at(-1)).toBe('online')
    expect(server.pages[0]!.name).toBe('페이지 1')
    expect(a.pages).toEqual(server.pages)
    expect(a.rejected).toBe(1)
    expect(a.pending).toBe(false)
  })

  it('권한이 없어지면 다시 연결하지 않는다', async () => {
    const server = createServer([createPage('페이지 1')])
    const a = join(server)
    await settle()
    vi.mocked(fetchSharedWorkspace).mockRejectedValue(new ApiClientError('PROJECT_403', '', 403))
    server.dropAll(4403)
    await vi.advanceTimersByTimeAsync(60_000)
    expect(a.states.at(-1)).toBe('denied')
  })

  it('로그아웃되면 다시 연결하지 않고 알린다', async () => {
    const server = createServer([createPage('페이지 1')])
    const a = join(server)
    await settle()
    server.dropAll(1008)
    await vi.advanceTimersByTimeAsync(60_000)
    expect(a.states.at(-1)).toBe('login')
  })

  it('첫 편집은 바로 보내고 이어지는 편집은 모아 보낸다', async () => {
    const server = createServer([createPage('페이지 1')])
    const sent: ClientMessage[] = []
    const a = join({
      ...server,
      open: (id, handlers) => {
        const socket = server.open(id, handlers)
        return { ...socket, send: (message) => (sent.push(message), socket.send(message)) }
      },
    })
    await settle()
    a.edit((page) => ({ ...page, name: '1' }))
    await vi.advanceTimersByTimeAsync(1)
    expect(sent).toHaveLength(1)
    await vi.advanceTimersByTimeAsync(25)
    a.edit((page) => ({ ...page, name: '2' }))
    await vi.advanceTimersByTimeAsync(5)
    a.edit((page) => ({ ...page, name: '3' }))
    expect(sent).toHaveLength(1)
    await settle()
    expect(sent).toHaveLength(2)
    expect(server.pages[0]!.name).toBe('3')
  })

  it('연결되자마자 한 편집을 두 번 보내지 않는다', async () => {
    const server = createServer([createPage('페이지 1')])
    const sent: ClientMessage[] = []
    const session = createSyncSession(
      '1',
      {
        pages: () => undefined,
        remote: () => undefined,
        state: (state) => {
          if (state !== 'online') return
          const next = server.pages.map((page) => ({ ...page, name: '옮긴 페이지' }))
          session.push(diffPages(server.pages, next))
        },
        role: () => undefined,
        name: () => undefined,
        participants: () => undefined,
        pending: () => undefined,
        rejected: () => undefined,
      },
      (id, handlers) => {
        const socket = server.open(id, handlers)
        return { ...socket, send: (message) => (sent.push(message), socket.send(message)) }
      },
    )
    await settle()
    expect(sent.filter(({ type }) => type === 'edit')).toHaveLength(1)
    expect(server.pages[0]!.name).toBe('옮긴 페이지')
  })

  it('떠나기 직전의 편집도 보낸다', async () => {
    const server = createServer([createPage('페이지 1')])
    const a = join(server)
    await settle()
    a.edit((page) => ({ ...page, name: '마지막 편집' }))
    a.close()
    await settle()
    expect(server.pages[0]!.name).toBe('마지막 편집')
  })
})
