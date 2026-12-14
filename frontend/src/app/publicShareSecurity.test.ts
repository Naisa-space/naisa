import { readFile } from 'node:fs/promises'
import { describe, expect, it } from 'vitest'

const readFrontendFile = (path: string) =>
  readFile(new URL(`../../${path}`, import.meta.url), 'utf8')

describe('공개 공유 문서 보안 설정', () => {
  it('초기 HTML부터 referrer를 차단한다', async () => {
    const html = await readFrontendFile('index.html')
    expect(html).toContain('<meta name="referrer" content="no-referrer">')
  })

  it('Nginx가 토큰을 마스킹하고 공개 요청의 인증 정보를 제거한다', async () => {
    const nginx = await readFrontendFile('nginx.conf')
    expect(nginx).toContain('~^/shared/layouts/ /shared/layouts/[REDACTED]')
    expect(nginx).toContain('~^/api/public/layout-shares/ /api/public/layout-shares/[REDACTED]')
    expect(nginx).toContain('proxy_set_header Authorization ""')
    expect(nginx).toContain('proxy_set_header Cookie ""')
    expect(nginx).toContain('add_header Referrer-Policy "no-referrer" always')
  })
})
