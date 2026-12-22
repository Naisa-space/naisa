import { describe, expect, it } from 'vitest'

import { backendUrl, env } from './index'

describe('backendUrl', () => {
  it('puts relative backend paths on the backend origin', () => {
    expect(backendUrl('/mibt/images/v2/a.webp')).toBe(new URL('/mibt/images/v2/a.webp', env.backendBaseUrl).toString())
  })

  it('keeps absolute and protocol-relative URLs as they are', () => {
    expect(backendUrl('https://cdn.example.com/a.webp')).toBe('https://cdn.example.com/a.webp')
    expect(backendUrl('//cdn.example.com/a.webp')).toBe('//cdn.example.com/a.webp')
    expect(backendUrl('data:image/png;base64,AAAA')).toBe('data:image/png;base64,AAAA')
  })
})
