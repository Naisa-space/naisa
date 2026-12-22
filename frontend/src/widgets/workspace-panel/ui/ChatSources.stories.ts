import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, within } from 'storybook/test'

import ChatSources from './ChatSources.vue'

const meta = {
  title: '워크스페이스 패널/ChatSources',
  component: ChatSources,
  args: {
    sources: [
      { docId: '05_bibo', title: '비보', section: '비보란', url: 'https://encykorea.aks.ac.kr/Article/E0060401' },
      { docId: '05_bibo', title: '비보', section: '집에서의 비보', url: 'https://encykorea.aks.ac.kr/Article/E0060401' },
      { docId: '11_answer_policy', title: '풍수·사주 질문에 답하는 원칙', section: '답변 형식' },
    ],
  },
} satisfies Meta<typeof ChatSources>

export default meta
type Story = StoryObj<typeof meta>

export const GroupsSectionsByDocument: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const link = canvas.getByRole('link', { name: '비보' })
    await expect(link).toHaveAttribute('target', '_blank')
    await expect(link).toHaveAttribute('rel', 'noopener noreferrer')
    await expect(canvas.getByText(/비보란, 집에서의 비보/)).toBeInTheDocument()
    await expect(canvas.queryByRole('link', { name: /답하는 원칙/ })).toBeNull()
    await expect(canvas.getAllByRole('listitem')).toHaveLength(2)
  },
}
