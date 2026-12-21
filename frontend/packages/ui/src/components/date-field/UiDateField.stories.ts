import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, userEvent, within } from 'storybook/test'
import { ref } from 'vue'

import UiDateField from './UiDateField.vue'

const meta = {
  title: '공통/DateField',
  render: () => ({
    components: { UiDateField },
    setup: () => ({ day: ref('2026-03-14') }),
    template: `
      <div class="w-60">
        <UiDateField v-model="day" label="이사 예정일" min="2026-03-10" max="2026-04-20" />
        <output>{{ day || '없음' }}</output>
      </div>`,
  }),
} satisfies Meta

export default meta
type Story = StoryObj<typeof meta>
// 달력은 body에 붙으므로 문서 전체에서 찾는다.
const page = () => within(document.body)

export const PickWithMouse: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const field = canvas.getByRole('button', { name: '이사 예정일' })
    await expect(field).toHaveTextContent('2026년 3월 14일 (토)')
    await userEvent.click(field)
    // 범위 밖 날짜는 고를 수 없다.
    await expect(page().getByRole('button', { name: '3월 9일' })).toBeDisabled()
    await userEvent.click(page().getByRole('button', { name: '3월 20일' }))
    await expect(canvas.getByText('2026-03-20')).toBeVisible()
    await expect(page().queryByRole('dialog', { name: '이사 예정일 고르기' })).toBeNull()
  },
}

export const PickWithKeyboard: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    canvas.getByRole('button', { name: '이사 예정일' }).focus()
    await userEvent.keyboard('{Enter}')
    await expect(page().getByRole('button', { name: '3월 14일' })).toHaveFocus()
    // 한 주 뒤(3월 21일), 한 달 뒤(4월 21일)는 마지막 날 4월 20일로 맞춘다.
    await userEvent.keyboard('{ArrowDown}{PageDown}{Enter}')
    await expect(canvas.getByText('2026-04-20')).toBeVisible()
  },
}

export const Clear: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.click(canvas.getByRole('button', { name: '이사 예정일' }))
    await userEvent.click(page().getByRole('button', { name: '지우기' }))
    await expect(canvas.getByText('없음')).toBeVisible()
    await expect(canvas.getByRole('button', { name: '이사 예정일' })).toHaveTextContent('날짜 선택')
  },
}
