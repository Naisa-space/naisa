import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

import { describe, expect, it } from 'vitest'

import viteConfig from '../../../vite.config'

describe('MIBT asset routing', () => {
  it('proxies only the backend image prefix in Vite', () => {
    const proxy = viteConfig.server?.proxy

    expect(proxy).toHaveProperty('/mibt/images')
    expect(proxy).not.toHaveProperty('/mibt')
  })

  it('keeps the image proxy ahead of the SPA fallback in Nginx', () => {
    const nginx = readFileSync(
      fileURLToPath(new URL('../../../nginx.conf', import.meta.url)),
      'utf8',
    )
    const imageLocation = nginx.indexOf('location /mibt/images/')
    const spaLocation = nginx.indexOf('location / {')

    expect(imageLocation).toBeGreaterThanOrEqual(0)
    expect(spaLocation).toBeGreaterThan(imageLocation)
    expect(nginx).not.toContain('location /mibt {')
  })
})
