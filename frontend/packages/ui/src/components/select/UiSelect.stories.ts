import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, userEvent, within } from 'storybook/test'
import { ref } from 'vue'

import UiSelect from './UiSelect.vue'

const ROOMS = [
  { value: '', label: '전체 공간' },
  { value: 'living', label: '거실' },
  { value: 'study', label: '서재', hint: '방' },
  { value: 'bath', label: '욕실', disabled: true },
  { value: 'kitchen', label: '주방' },
  { value: 'bed', label: '침실' },
]

const meta = {
  title: '공통/Select',
  render: () => ({
    components: { UiSelect },
    setup: () => ({ room: ref(''), options: ROOMS }),
    template: `
      <div class="flex w-48 flex-col gap-2">
        <label for="room" class="text-gray700-label">방</label>
        <UiSelect id="room" v-model="room" :options="options" />
        <output>{{ room || '전체' }}</output>
      </div>`,
  }),
} satisfies Meta

export default meta
type Story = StoryObj<typeof meta>
// 목록은 body에 붙으므로 문서 전체에서 찾는다.
const page = () => within(document.body)

export const PickWithMouse: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const box = canvas.getByRole('combobox', { name: '방' })
    await expect(box).toHaveTextContent('전체 공간')
    await userEvent.click(box)
    await expect(box).toHaveAttribute('aria-expanded', 'true')
    // 고를 수 없는 항목은 눌러도 그대로다.
    await userEvent.click(page().getByRole('option', { name: '욕실' }))
    await expect(box).toHaveAttribute('aria-expanded', 'true')
    await userEvent.click(page().getByRole('option', { name: '주방' }))
    await expect(box).toHaveAttribute('aria-expanded', 'false')
    await expect(canvas.getByText('kitchen')).toBeVisible()
    await expect(box).toHaveFocus()
  },
}

export const PickWithKeyboard: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const box = canvas.getByRole('combobox', { name: '방' })
    box.focus()
    await userEvent.keyboard('{ArrowDown}')
    await expect(page().getByRole('listbox')).toBeVisible()
    // 거실 → 서재 → 욕실(못 고름)을 건너 주방
    await userEvent.keyboard('{ArrowDown}{ArrowDown}{ArrowDown}{Enter}')
    await expect(canvas.getByText('kitchen')).toBeVisible()
    await userEvent.keyboard('{ArrowDown}{Escape}')
    await expect(page().queryByRole('listbox')).toBeNull()
    await expect(canvas.getByText('kitchen')).toBeVisible()
  },
}

export const ClosesOutside: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.click(canvas.getByRole('combobox', { name: '방' }))
    await userEvent.click(canvas.getByText('전체'))
    await expect(page().queryByRole('listbox')).toBeNull()
  },
}

export const ShowsHint: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const box = canvas.getByRole('combobox', { name: '방' })
    await userEvent.click(box)
    await userEvent.click(page().getByRole('option', { name: /서재/ }))
    // 이름을 바꾼 방은 원래 종류를 흐리게 함께 보여 준다.
    await expect(box).toHaveTextContent('서재방')
  },
}
