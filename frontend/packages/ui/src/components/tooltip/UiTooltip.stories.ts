import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, userEvent, waitFor, within } from 'storybook/test'

import UiTooltip from './UiTooltip.vue'

const meta = {
  title: '공통/Tooltip',
  render: () => ({
    components: { UiTooltip },
    template: `
      <div class="flex gap-4 p-4">
        <UiTooltip text="이름 바꾸기">
          <button type="button" aria-label="페이지 이름 바꾸기" class="size-8 rounded-button bg-gray100">✎</button>
        </UiTooltip>
        <button type="button">다음</button>
      </div>`,
  }),
} satisfies Meta

export default meta
type Story = StoryObj<typeof meta>
// 말풍선은 body에 붙으므로 문서 전체에서 찾는다.
const bubble = () => document.body.querySelector('[aria-hidden="true"].fixed')

export const ShowOnHover: Story = {
  play: async ({ canvasElement }) => {
    const button = within(canvasElement).getByRole('button', { name: '페이지 이름 바꾸기' })
    await expect(bubble()).toBeNull()
    await userEvent.hover(button)
    await waitFor(() => expect(bubble()).toHaveTextContent('이름 바꾸기'))
    await userEvent.unhover(button)
    await waitFor(() => expect(bubble()).toBeNull())
  },
}

export const ShowOnKeyboardFocus: Story = {
  play: async ({ canvasElement }) => {
    await userEvent.tab()
    await expect(
      within(canvasElement).getByRole('button', { name: '페이지 이름 바꾸기' }),
    ).toHaveFocus()
    await waitFor(() => expect(bubble()).toHaveTextContent('이름 바꾸기'))
    await userEvent.tab()
    await waitFor(() => expect(bubble()).toBeNull())
  },
}
