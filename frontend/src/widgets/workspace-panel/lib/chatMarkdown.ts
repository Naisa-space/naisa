import MarkdownIt from 'markdown-it'
import { h, type VNodeChild } from 'vue'

const markdown = new MarkdownIt({ html: false, breaks: true, linkify: true })
type Token = ReturnType<typeof markdown.parse>[number]
const allowedTags = new Set([
  'p',
  'h1',
  'h2',
  'h3',
  'h4',
  'h5',
  'h6',
  'strong',
  'em',
  's',
  'ul',
  'ol',
  'li',
  'blockquote',
  'a',
  'table',
  'thead',
  'tbody',
  'tr',
  'th',
  'td',
])

function safeHref(value: string): boolean {
  // oxlint-disable-next-line no-control-regex -- URL 안의 공백과 제어 문자를 명시적으로 차단한다.
  if (!/^(https?:\/\/|mailto:)/i.test(value) || /[\u0000-\u0020\u007f]/.test(value)) return false
  try {
    return ['http:', 'https:', 'mailto:'].includes(new URL(value).protocol)
  } catch {
    return false
  }
}

// 파서의 기본 차단 정책에 더해 절대 HTTP(S)·메일 주소만 링크로 허용한다.
const validateLink = markdown.validateLink.bind(markdown)
markdown.validateLink = (url) => validateLink(url) && safeHref(url)

function renderTokens(tokens: Token[]): VNodeChild[] {
  let index = 0
  function children(): VNodeChild[] {
    const result: VNodeChild[] = []
    while (index < tokens.length) {
      const token = tokens[index++]!
      if (token.nesting === -1) break
      if (token.children) {
        result.push(...renderTokens(token.children))
      } else if (token.nesting === 1) {
        const content = children()
        if (token.hidden || !allowedTags.has(token.tag)) {
          result.push(...content)
          continue
        }
        const attrs: Record<string, string> = {}
        if (token.tag === 'a') {
          const href = String(token.attrGet('href') ?? '')
          if (!safeHref(href)) {
            result.push(...content)
            continue
          }
          Object.assign(attrs, { href, target: '_blank', rel: 'noopener noreferrer' })
        }
        if (token.tag === 'ol' && token.attrGet('start'))
          attrs.start = String(token.attrGet('start'))
        if (token.tag === 'table') attrs.tabindex = '0'
        result.push(h(token.tag, attrs, content))
      } else if (token.type === 'fence' || token.type === 'code_block') {
        result.push(
          h('pre', { tabindex: 0, 'aria-label': '코드 블록' }, [h('code', token.content)]),
        )
      } else if (token.type === 'code_inline') {
        result.push(h('code', token.content))
      } else if (token.type === 'softbreak' || token.type === 'hardbreak') {
        result.push(h('br'))
      } else if (token.type === 'hr') {
        result.push(h('hr'))
      } else {
        // HTML·이미지·알 수 없는 토큰은 문자열로만 표시하고 속성은 복사하지 않는다.
        result.push(token.content)
      }
    }
    return result
  }
  return children()
}

/** 조각이 아닌 현재까지 누적된 답변 전체를 파싱하고 안전한 Vue 노드를 만든다. */
export function renderChatMarkdown(content: string): VNodeChild[] {
  return renderTokens(markdown.parse(content, {}))
}
