import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, within } from 'storybook/test'

import ChatMarkdown from './ChatMarkdown.vue'

const meta = {
  title: '워크스페이스 패널/ChatMarkdown',
  component: ChatMarkdown,
  args: {
    content: [
      '## 소파 배치 추천',
      '**창가에서 한 칸 띄우기**와 *동선 확보*를 추천해요.',
      '',
      '1. 소파를 옮겨요.',
      '2. 문 앞을 비워요.',
      '   - 통로를 확인해요.',
      '',
      '> 치수는 먼저 확인해 주세요.',
      '',
      '[참고 자료](https://example.com) · `2200 mm`',
      '',
      '```js',
      'const width = 2200',
      '```',
    ].join('\n'),
  },
  decorators: [
    () => ({
      template:
        '<div class="max-w-80 rounded-2xl bg-gray100 p-4 text-sm text-black"><story /></div>',
    }),
  ],
} satisfies Meta<typeof ChatMarkdown>

export default meta
type Story = StoryObj<typeof meta>

export const FormattedAnswer: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(
      canvas.getByRole('heading', { level: 2, name: '소파 배치 추천' }),
    ).toBeInTheDocument()
    await expect(canvas.getByText('창가에서 한 칸 띄우기').tagName).toBe('STRONG')
    await expect(canvas.getByText('동선 확보').tagName).toBe('EM')
    await expect(canvasElement.querySelectorAll('ol > li')).toHaveLength(2)
    await expect(canvasElement.querySelector('ul > li')).toHaveTextContent('통로를 확인해요.')
    await expect(canvasElement.querySelector('blockquote')).toHaveTextContent(
      '치수는 먼저 확인해 주세요.',
    )
    await expect(canvasElement.querySelector('pre code')).toHaveTextContent('const width = 2200')
    await expect(canvas.getByText('2200 mm').tagName).toBe('CODE')
    await expect(canvas.getByRole('link')).toHaveAttribute('rel', 'noopener noreferrer')
  },
}

export const UntrustedAnswer: Story = {
  args: {
    content:
      '<script>alert(1)</script>\n<img src=x onerror="alert(1)">\n\n[위험](javascript:alert%281%29) [파일](file:///etc/passwd) [상대](/admin) [데이터](data:text/html,test)\n\n[허용](https://example.com) [메일](mailto:hello@example.com)',
  },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvasElement.querySelector('script, img, iframe')).toBeNull()
    await expect(canvas.getByText(/<script>alert\(1\)<\/script>/)).toBeInTheDocument()
    await expect(canvas.getAllByRole('link')).toHaveLength(2)
    await expect(canvas.getByRole('link', { name: '허용' })).toHaveAttribute(
      'href',
      'https://example.com',
    )
    await expect(canvas.getByRole('link', { name: '메일' })).toHaveAttribute(
      'href',
      'mailto:hello@example.com',
    )
  },
}

export const LongContent: Story = {
  args: {
    content: `https://example.com/${'long-path'.repeat(50)}\n\n\`\`\`\n${'long_code_'.repeat(60)}\n\`\`\``,
  },
  play: async ({ canvasElement }) => {
    const element = canvasElement.querySelector<HTMLElement>('.chat-markdown')!
    await expect(element.scrollWidth).toBeLessThanOrEqual(element.clientWidth)
    const code = element.querySelector('pre')!
    await expect(code.scrollWidth).toBeGreaterThan(code.clientWidth)
  },
}
