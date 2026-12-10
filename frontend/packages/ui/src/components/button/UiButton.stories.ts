import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, within } from 'storybook/test'

import UiButton from './UiButton.vue'

const onClick = fn()

const meta = {
  title: '공통/Button',
  component: UiButton,
  args: { variant: 'primary', size: 'md', disabled: false, loading: false },
  argTypes: {
    variant: {
      control: 'select',
      options: ['primary', 'secondary', 'outline', 'ghost', 'accent', 'dangerline', 'danger'],
    },
    size: { control: 'inline-radio', options: ['lg', 'md', 'sm'] },
  },
  beforeEach: () => {
    onClick.mockClear()
  },
  render: (args) => ({
    components: { UiButton },
    setup: () => ({ args, onClick }),
    template: '<UiButton v-bind="args" @click="onClick">견적 요청하기</UiButton>',
  }),
} satisfies Meta<typeof UiButton>

export default meta
type Story = StoryObj<typeof meta>

export const Primary: Story = {
  play: async ({ canvasElement }) => {
    await userEvent.click(within(canvasElement).getByRole('button', { name: '견적 요청하기' }))
    await expect(onClick).toHaveBeenCalledOnce()
  },
}

export const Disabled: Story = {
  args: { disabled: true },
  play: async ({ canvasElement }) => {
    const button = within(canvasElement).getByRole('button')
    await expect(button).toBeDisabled()
    button.click()
    await expect(onClick).not.toHaveBeenCalled()
  },
}

export const Loading: Story = {
  args: { loading: true, loadingText: '요청 중…' },
  play: async ({ canvasElement }) => {
    const button = within(canvasElement).getByRole('button', { name: '요청 중…' })
    button.click()
    await expect(button).toHaveAttribute('aria-busy', 'true')
    await expect(onClick).not.toHaveBeenCalled()
  },
}

export const AllVariants: Story = {
  render: () => ({
    components: { UiButton },
    setup: () => ({
      rows: [
        ['primary', '견적 요청하기'],
        ['secondary', '가구 추가'],
        ['outline', '배치도 공유'],
        ['ghost', '취소'],
        ['accent', '업체 확정'],
        ['dangerline', '회원 탈퇴'],
        ['danger', '탈퇴하기'],
      ],
      sizes: ['lg', 'md', 'sm'],
    }),
    template: `
      <div class="flex flex-col gap-3">
        <div v-for="[variant, label] in rows" :key="variant" class="flex items-center gap-3">
          <UiButton v-for="size in sizes" :key="size" :variant="variant" :size="size">{{ label }}</UiButton>
          <UiButton :variant="variant" disabled>{{ label }}</UiButton>
        </div>
      </div>`,
  }),
}
