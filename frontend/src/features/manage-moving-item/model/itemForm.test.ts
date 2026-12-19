import { describe, expect, it } from 'vitest'

import { emptyItemForm, itemFormOf, toItemRequest } from './itemForm'

describe('이삿짐 품목 입력', () => {
  it('치수를 비우면 미산정(null)으로 보낸다', () => {
    const result = toItemRequest({ ...emptyItemForm(), name: '  책 박스 ', quantity: '3', widthMm: '400.5' })
    expect(result.request).toEqual({
      kind: 'BOX', name: '책 박스', roomId: null, quantity: 3, widthMm: 400.5, depthMm: null, heightMm: null,
    })
  })

  it('수량과 치수는 양수만 허용한다', () => {
    const result = toItemRequest({
      ...emptyItemForm(), name: '박스', quantity: '0', widthMm: '-1', depthMm: '0', heightMm: '1.0001',
    })
    expect(result.errors).toMatchObject({
      quantity: expect.any(String),
      widthMm: expect.any(String),
      depthMm: expect.any(String),
      heightMm: expect.any(String),
    })
    expect(toItemRequest({ ...emptyItemForm(), name: '박스', quantity: '1.5' }).errors?.quantity).toBeDefined()
    expect(toItemRequest({ ...emptyItemForm(), name: '박스', quantity: '10000' }).errors?.quantity).toBeDefined()
    expect(toItemRequest({ ...emptyItemForm(), name: '박스', widthMm: '1000001' }).errors?.widthMm).toBeDefined()
  })

  it('type="number" 입력이 숫자로 들어와도 검증한다', () => {
    const result = toItemRequest({ ...emptyItemForm(), name: '박스', quantity: 3, widthMm: 400, depthMm: '', heightMm: 250.5 })
    expect(result.request).toMatchObject({ quantity: 3, widthMm: 400, depthMm: null, heightMm: 250.5 })
  })

  it('이름은 공백만으로 둘 수 없다', () => {
    expect(toItemRequest({ ...emptyItemForm(), name: '   ' }).errors?.name).toBeDefined()
  })

  it('기존 품목 값을 그대로 채운다', () => {
    const form = itemFormOf({
      id: 1, source: 'OWNED_FURNITURE', sourceFurnitureId: 'sofa', sourceFurnitureKind: 'sofa', kind: 'FURNITURE',
      name: '소파', roomKey: 'room-1', roomId: 'room-1', roomName: '거실', quantity: 1,
      widthMm: 1800, depthMm: null, heightMm: 900, included: true, volumeEstimated: false, volumeM3: null,
      createdAt: '', updatedAt: '',
    })
    expect(form).toMatchObject({ kind: 'FURNITURE', roomId: 'room-1', widthMm: '1800', depthMm: '', heightMm: '900' })
    expect(toItemRequest(form).request?.roomId).toBe('room-1')
  })
})
