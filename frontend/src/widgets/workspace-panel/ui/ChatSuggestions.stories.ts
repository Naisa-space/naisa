import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, within } from 'storybook/test'

import ChatSuggestions from './ChatSuggestions.vue'

const onPreview = fn()
const onCreate = fn()

const meta = {
  title: '작업 패널/ChatSuggestions',
  component: ChatSuggestions,
  args: { suggestions: [{ summary: '소파를 북쪽 벽에 붙여 문 앞을 비워요' }] },
  beforeEach: () => {
    onPreview.mockClear()
    onCreate.mockClear()
  },
  render: (args) => ({
    components: { ChatSuggestions },
    setup: () => ({ args, onPreview, onCreate }),
    template: '<ChatSuggestions v-bind="args" @preview="onPreview" @create="onCreate" />',
  }),
} satisfies Meta<typeof ChatSuggestions>

export default meta
type Story = StoryObj<typeof meta>

export const One: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    // 하나면 요약은 답변 본문에 있으므로 단추만 보인다.
    await expect(canvas.queryByText('소파를 북쪽 벽에 붙여 문 앞을 비워요')).toBeNull()
    await userEvent.click(canvas.getByRole('button', { name: '미리보기' }))
    await expect(onPreview).toHaveBeenCalledWith(0)
    await userEvent.click(canvas.getByRole('button', { name: '새 페이지로 만들기' }))
    await expect(onCreate).toHaveBeenCalledWith(0)
  },
}

export const Created: Story = {
  args: { suggestions: [{ summary: '소파를 북쪽 벽에 붙여 문 앞을 비워요', created: true }] },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByRole('status')).toHaveTextContent('새 페이지로 만들었어요')
    await expect(canvas.queryByRole('button', { name: '새 페이지로 만들기' })).toBeNull()
  },
}

export const ViewOnly: Story = {
  args: { canCreate: false },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByRole('button', { name: '미리보기' })).toBeInTheDocument()
    await expect(canvas.queryByRole('button', { name: '새 페이지로 만들기' })).toBeNull()
  },
}

export const SeveralPages: Story = {
  args: {
    suggestions: [
      { summary: '거실 소파를 창가로 옮겨요' },
      { summary: '안방 침대를 문에서 떨어뜨려요' },
    ],
  },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByText('거실 소파를 창가로 옮겨요')).toBeInTheDocument()
    await expect(canvas.getByText('안방 침대를 문에서 떨어뜨려요')).toBeInTheDocument()
    await userEvent.click(canvas.getByRole('button', { name: '추천 2 미리보기' }))
    await expect(onPreview).toHaveBeenCalledWith(1)
    await userEvent.click(canvas.getByRole('button', { name: '추천 1 미리보기' }))
    await expect(onPreview).toHaveBeenLastCalledWith(0)
    await userEvent.click(canvas.getByRole('button', { name: '추천 2 새 페이지로 만들기' }))
    await expect(onCreate).toHaveBeenCalledWith(1)
  },
}

export const Rejected: Story = {
  args: {
    suggestions: [
      { summary: '거실 소파를 창가로 옮겨요' },
      { summary: '', error: '추천한 페이지가 지금 워크스페이스에 없어요.' },
    ],
  },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const alerts = canvas.getAllByRole('alert')
    await expect(alerts).toHaveLength(1)
    await expect(alerts[0]).toHaveTextContent('추천한 페이지가 지금 워크스페이스에 없어요.')
  },
}
