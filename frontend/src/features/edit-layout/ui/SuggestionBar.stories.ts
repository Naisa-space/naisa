import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, within } from 'storybook/test'

import SuggestionBar from './SuggestionBar.vue'

const onApply = fn()
const onCancel = fn()

const meta = {
  title: '배치 편집/SuggestionBar',
  component: SuggestionBar,
  args: {
    report: {
      summary: '소파를 북쪽 벽에 붙여 문 앞을 비워요',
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
  },
  render: (args) => ({
    components: { SuggestionBar },
    setup: () => ({ args, onApply, onCancel }),
    template: '<SuggestionBar v-bind="args" @apply="onApply" @cancel="onCancel" />',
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
    await userEvent.click(canvas.getByRole('button', { name: '닫기' }))
    await expect(onCancel).toHaveBeenCalledOnce()
  },
}
