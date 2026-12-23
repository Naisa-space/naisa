import { beforeEach, expect, it, vi } from 'vitest'
import { koreanDate, trackVisit } from './trackVisit'

const mocks = vi.hoisted(() => ({ post: vi.fn(), csrf: vi.fn() }))
vi.mock('@/shared/api', () => ({ apiClient: { post: mocks.post }, getCsrfToken: mocks.csrf }))

beforeEach(() => {
  vi.resetAllMocks()
  const store = new Map<string, string>()
  vi.stubGlobal('localStorage', {
    getItem: (key: string) => store.get(key) ?? null,
    setItem: (key: string, value: string) => store.set(key, value),
  })
  mocks.csrf.mockResolvedValue('csrf')
  mocks.post.mockResolvedValue({})
})

it('uses the Korean date', () => {
  expect(koreanDate(new Date('2026-12-23T15:30:00Z'))).toBe('2026-12-24')
  expect(koreanDate(new Date('2026-12-23T14:59:00Z'))).toBe('2026-12-23')
})

it('sends once a day per person with a stable browser id', async () => {
  const day = new Date('2026-12-23T03:00:00Z')
  await trackVisit('anon', day)
  await trackVisit('anon', day)
  expect(mocks.post).toHaveBeenCalledTimes(1)
  const [path, body, config] = mocks.post.mock.calls[0]!
  expect(path).toBe('/visits')
  expect(body.visitorId).toMatch(/^[0-9a-f-]{36}$/)
  expect(config).toEqual({ headers: { 'X-XSRF-TOKEN': 'csrf' } })

  await trackVisit('user:7', day)
  await trackVisit('anon', new Date('2026-12-24T03:00:00Z'))
  expect(mocks.post).toHaveBeenCalledTimes(3)
  expect(new Set(mocks.post.mock.calls.map((call) => call[1].visitorId)).size).toBe(1)
})

it('retries later when sending fails', async () => {
  const day = new Date('2026-12-23T03:00:00Z')
  mocks.post.mockRejectedValueOnce(new Error('network'))
  await expect(trackVisit('anon', day)).resolves.toBeUndefined()
  await trackVisit('anon', day)
  expect(mocks.post).toHaveBeenCalledTimes(2)
})
