import { describe, expect, it, vi } from 'vitest'

import { createSseParser } from './sse'

describe('createSseParser', () => {
  it('청크 중간에서 끊긴 이벤트와 CRLF를 복원한다', () => {
    const event = vi.fn()
    const parser = createSseParser(event)

    parser.push('event: message\r\ndata: {"delta":"안')
    parser.push('녕"}\r\n\r\nevent: done\ndata: {"messageId":3}\n\n')

    expect(event).toHaveBeenNthCalledWith(1, {
      event: 'message',
      data: '{"delta":"안녕"}',
    })
    expect(event).toHaveBeenNthCalledWith(2, {
      event: 'done',
      data: '{"messageId":3}',
    })
  })

  it('여러 data 줄과 마지막 구분자 없는 이벤트를 처리한다', () => {
    const event = vi.fn()
    const parser = createSseParser(event)

    parser.push('event: error\ndata: 첫 줄\ndata: 둘째 줄')
    parser.finish()

    expect(event).toHaveBeenCalledWith({ event: 'error', data: '첫 줄\n둘째 줄' })
  })
})
