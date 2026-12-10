import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, userEvent, waitFor, within } from 'storybook/test'
import { ref } from 'vue'

import UiButton from '../button/UiButton.vue'
import UiModal from './UiModal.vue'

const meta = {
  title: '공통/Modal',
  render: () => ({
    components: { UiButton, UiModal },
    setup: () => ({ open: ref(false) }),
    template: `
      <UiButton variant="dangerline" @click="open = true">작업 삭제</UiButton>
      <UiModal v-model:open="open" title="작업을 삭제할까요?">
        <p class="text-gray700-sub">이 작업은 되돌릴 수 없어요.</p>
        <template #actions>
          <UiButton variant="ghost" @click="open = false">취소</UiButton>
          <UiButton variant="danger" @click="open = false">삭제하기</UiButton>
        </template>
      </UiModal>`,
  }),
} satisfies Meta

export default meta
type Story = StoryObj<typeof meta>

export const Closed: Story = {}

export const FocusMovesAndReturns: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const trigger = canvas.getByRole('button', { name: '작업 삭제' })
    await userEvent.click(trigger)
    const dialog = canvas.getByRole('dialog', { name: '작업을 삭제할까요?' })
    await expect(dialog).toContainElement(document.activeElement as HTMLElement)
    await userEvent.click(canvas.getByRole('button', { name: '취소' }))
    await waitFor(() => expect(trigger).toHaveFocus())
  },
}
