import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, userEvent, within } from 'storybook/test'

import UiPasswordField from './UiPasswordField.vue'

const meta = {
  title: '공통/PasswordField',
  component: UiPasswordField,
  args: { label: '비밀번호', modelValue: 'abc12345!' },
  decorators: [() => ({ template: '<div class="max-w-sm"><story /></div>' })],
} satisfies Meta<typeof UiPasswordField>

export default meta
type Story = StoryObj<typeof meta>

export const Default: Story = {}
export const WithError: Story = { args: { error: '비밀번호 조건을 확인해 주세요.' } }

export const ToggleVisibility: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const input = canvas.getByLabelText('비밀번호')
    await expect(input).toHaveAttribute('type', 'password')

    await userEvent.click(canvas.getByRole('button', { name: '비밀번호 보기' }))
    await expect(input).toHaveAttribute('type', 'text')
    await expect(input).toHaveValue('abc12345!')
    const hide = canvas.getByRole('button', { name: '비밀번호 숨기기' })
    await expect(hide).toHaveAttribute('aria-pressed', 'true')

    await userEvent.click(hide)
    await expect(input).toHaveAttribute('type', 'password')
    await expect(canvas.getByRole('button', { name: '비밀번호 보기' })).toHaveAttribute('aria-pressed', 'false')
  },
}
