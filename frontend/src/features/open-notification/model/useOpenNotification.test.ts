import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { type NotificationTarget, type ServiceNotification, useNotificationStore } from '@/entities/notification'
import { fetchPartnerRequest, fetchReceivedOffer } from '@/entities/quote-offer'
import { ApiClientError } from '@/shared/api'

import { destinationOf } from '../lib/destination'
import { useOpenNotification } from './useOpenNotification'

const push = vi.hoisted(() => vi.fn())
vi.mock('vue-router', () => ({ useRouter: () => ({ push }) }))
vi.mock('@/entities/quote-offer', async (original) => ({
  ...(await original<typeof import('@/entities/quote-offer')>()),
  fetchPartnerRequest: vi.fn(),
  fetchReceivedOffer: vi.fn(),
}))

const target = (screen: NotificationTarget['screen'], ids: Partial<NotificationTarget>): NotificationTarget =>
  ({ screen, projectId: null, requestId: null, offerId: null, matchId: null, ...ids })
const notification = (to: NotificationTarget): ServiceNotification =>
  ({ id: 1, type: 'OFFER_RECEIVED', title: '', body: '', target: to, read: false, createdAt: '' })
const offer = target('OFFER', { projectId: 1, requestId: 2, offerId: 3 })

beforeEach(() => {
  vi.resetAllMocks()
  setActivePinia(createPinia())
  vi.spyOn(useNotificationStore(), 'read').mockResolvedValue()
})

describe('알림에서 이동', () => {
  it.each([
    [target('QUOTE_REQUEST', { projectId: 1, requestId: 2 }), '/work-spaces/1/quotes/2'],
    [offer, '/work-spaces/1/quotes/2/offers/3'],
    [target('MATCH', { projectId: 1, matchId: 4 }), '/work-spaces/1/matches/4'],
    [target('PARTNER_REQUEST', { requestId: 2 }), '/partner/console/requests/2'],
    [target('PARTNER_OFFER', { offerId: 3 }), '/partner/console/offers/3'],
    [target('PARTNER_MATCH', { matchId: 4 }), '/partner/console/matches/4'],
    [target('MATCH', { matchId: 4 }), undefined],
  ])('%o', (to, path) => expect(destinationOf(to)?.path).toBe(path))

  it('볼 수 있으면 읽음으로 바꾸고 이동한다', async () => {
    vi.mocked(useNotificationStore().read).mockRejectedValueOnce(new Error('읽음 실패'))
    const { open, notice } = useOpenNotification()
    await open(notification(offer))
    expect(useNotificationStore().read).toHaveBeenCalledWith(1)
    expect(push).toHaveBeenCalledWith('/work-spaces/1/quotes/2/offers/3')
    expect(notice.value).toBe('')
  })

  it('권한이 없거나 대상이 없으면 이동하지 않고 안내한다', async () => {
    const { open, notice } = useOpenNotification()
    vi.mocked(fetchReceivedOffer).mockRejectedValueOnce(new ApiClientError('PROJECT_403', '', 403))
    await open(notification(offer))
    expect(notice.value).toContain('권한이 바뀌었어요')
    vi.mocked(fetchPartnerRequest).mockRejectedValueOnce(new ApiClientError('QUOTE_404', '', 404))
    await open(notification(target('PARTNER_REQUEST', { requestId: 2 })))
    expect(notice.value).toContain('모집이 끝났거나')
    vi.mocked(fetchPartnerRequest).mockRejectedValueOnce(new ApiClientError('PARTNER_SUSPENDED', '이용 정지', 403))
    await open(notification(target('PARTNER_REQUEST', { requestId: 2 })))
    expect(notice.value).toBe('이용 정지')
    expect(push).not.toHaveBeenCalled()
  })

  it('통신 오류면 이동한 화면이 다시 시도하게 한다', async () => {
    vi.mocked(fetchReceivedOffer).mockRejectedValueOnce(new ApiClientError('NETWORK_ERROR', ''))
    await useOpenNotification().open(notification(offer))
    expect(push).toHaveBeenCalled()
  })
})
