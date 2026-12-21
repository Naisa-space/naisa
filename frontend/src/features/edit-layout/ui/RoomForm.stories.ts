import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, within } from 'storybook/test'

import RoomForm from './RoomForm.vue'

const onSubmit = fn()

const meta = {
  title: '배치 편집/RoomForm',
  component: RoomForm,
  beforeEach: () => {
    onSubmit.mockClear()
  },
  render: () => ({
    components: { RoomForm },
    setup: () => ({ onSubmit }),
    template: '<div class="w-80 bg-white p-4"><RoomForm @submit="onSubmit" /></div>',
  }),
} satisfies Meta<typeof RoomForm>

export default meta
type Story = StoryObj<typeof meta>

export const CreateRoom: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const width = canvas.getByLabelText('가로(mm)')
    await userEvent.clear(width)
    await userEvent.type(width, '4200')
    await userEvent.click(canvas.getByRole('button', { name: '방 만들기' }))
    await expect(onSubmit).toHaveBeenCalledWith(expect.objectContaining({ width: 4200 }))
  },
}

export const InvalidInput: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const width = canvas.getByLabelText('가로(mm)')
    await userEvent.clear(width)
    await userEvent.type(width, '0')
    // 목록은 body에 붙으므로 문서 전체에서 찾는다.
    await userEvent.click(canvas.getByRole('combobox', { name: '창 위치' }))
    await userEvent.click(within(document.body).getByRole('option', { name: '아래쪽 벽' }))
    await userEvent.click(canvas.getByRole('button', { name: '방 만들기' }))
    await expect(width).toBeInvalid()
    await expect(canvas.getByText('문과 다른 벽을 골라 주세요')).toBeVisible()
    await expect(onSubmit).not.toHaveBeenCalled()
  },
}
