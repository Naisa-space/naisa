import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, within } from 'storybook/test'

import FengshuiBox from './FengshuiBox.vue'

const meta = {
  title: '공통/FengshuiBox',
  component: FengshuiBox,
  args: { size: 160, decorative: false },
} satisfies Meta<typeof FengshuiBox>

export default meta
type Story = StoryObj<typeof meta>

export const Named: Story = {
  play: async ({ canvasElement }) => {
    await expect(within(canvasElement).getByRole('img', { name: '풍수 선생 남이사' })).toBeInTheDocument()
  },
}

export const Decorative: Story = {
  args: { size: 32, decorative: true },
  play: async ({ canvasElement }) => {
    await expect(within(canvasElement).queryByRole('img', { name: '풍수 선생 남이사' })).toBeNull()
  },
}
