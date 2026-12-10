import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, userEvent, within } from 'storybook/test'
import { computed, ref } from 'vue'

import UiTextField from './UiTextField.vue'

const meta = {
  title: '공통/TextField',
  component: UiTextField,
  args: { label: '출발지 주소', modelValue: '서울시 마포구' },
} satisfies Meta<typeof UiTextField>

export default meta
type Story = StoryObj<typeof meta>

export const Default: Story = {}
export const Hint: Story = { args: { hint: '동까지만 적어도 괜찮아요' } }
export const Disabled: Story = {
  render: (args) => ({
    components: { UiTextField },
    setup: () => ({ args }),
    template: '<UiTextField v-bind="args" disabled />',
  }),
}

export const ErrorKeepsValue: Story = {
  render: () => ({
    components: { UiTextField },
    setup() {
      const value = ref('')
      const error = computed(() =>
        value.value && !/^\d{3}-\d{4}-\d{4}$/.test(value.value)
          ? '연락처 형식에 맞게 입력해 주세요'
          : '',
      )
      return { value, error }
    },
    template: '<UiTextField v-model="value" label="연락처" :error="error" />',
  }),
  play: async ({ canvasElement }) => {
    const input = within(canvasElement).getByLabelText('연락처')
    await userEvent.type(input, '010-12')
    await expect(input).toHaveValue('010-12')
    await expect(input).toBeInvalid()
    await expect(input).toHaveAccessibleDescription('연락처 형식에 맞게 입력해 주세요')
    await userEvent.type(input, '34-5678')
    await expect(input).toBeValid()
  },
}
