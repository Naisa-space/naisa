import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, within } from 'storybook/test'

import SuggestionBar from './SuggestionBar.vue'

const onApply = fn()
const onCancel = fn()
const onSave = fn()

const meta = {
  title: '배치 편집/SuggestionBar',
  component: SuggestionBar,
  args: {
    report: {
      summary: '소파를 북쪽 벽에 붙여 문 앞을 비워요',
      mibt: '내추럴 우드',
      moved: 1,
      missing: 0,
      issuesBefore: 1,
      issuesAfter: 0,
    },
    canApply: true,
  },
  beforeEach: () => {
    onApply.mockClear()
    onCancel.mockClear()
    onSave.mockClear()
  },
  render: (args) => ({
    components: { SuggestionBar },
    setup: () => ({ args, onApply, onCancel, onSave }),
    template:
      '<SuggestionBar v-bind="args" @apply="onApply" @save="onSave" @cancel="onCancel" />',
  }),
} satisfies Meta<typeof SuggestionBar>

export default meta
type Story = StoryObj<typeof meta>

export const ClearsIssues: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByText(/1개에서 0개가 돼요/)).toBeInTheDocument()
    await userEvent.click(canvas.getByRole('button', { name: '이대로 적용' }))
    await expect(onApply).toHaveBeenCalledOnce()
  },
}

export const AddsIssues: Story = {
  args: {
    report: {
      summary: '소파를 창가 쪽으로 돌려요',
      moved: 1,
      missing: 1,
      issuesBefore: 1,
      issuesAfter: 2,
    },
  },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByRole('status')).toHaveClass('alert-orange50-warning')
    await expect(canvas.getByText(/지금 없는 가구 1개는 빼고/)).toBeInTheDocument()
  },
}

export const ViewOnly: Story = {
  args: { canApply: false },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvas.queryByRole('button', { name: '이대로 적용' })).toBeNull()
    await expect(canvas.queryByRole('button', { name: '새 추천안으로 저장' })).toBeNull()
    await userEvent.click(canvas.getByRole('button', { name: '닫기' }))
    await expect(onCancel).toHaveBeenCalledOnce()
  },
}

export const SavesAsNewPage: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.click(canvas.getByRole('button', { name: '새 추천안으로 저장' }))
    await expect(onSave).toHaveBeenCalledOnce()
    await expect(onApply).not.toHaveBeenCalled()
  },
}

export const PageLimitReached: Story = {
  args: { saveError: '페이지는 50개까지 만들 수 있어요. 쓰지 않는 페이지를 지운 뒤 다시 저장해 주세요.' },
  play: async ({ canvasElement }) => {
    await expect(within(canvasElement).getByRole('alert')).toHaveTextContent('50개까지')
  },
}
