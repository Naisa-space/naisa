import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, userEvent, within } from 'storybook/test'
import { ref } from 'vue'

import UiSegmentedControl from './UiSegmentedControl.vue'

const meta = {
  title: '공통/SegmentedControl',
  render: () => ({
    components: { UiSegmentedControl },
    setup: () => ({
      mode: ref('3d'),
      options: [
        { value: '2d', label: '2D' },
        { value: '3d', label: '3D' },
      ],
    }),
    template: '<UiSegmentedControl v-model="mode" label="보기 방식" :options="options" />',
  }),
} satisfies Meta

export default meta

export const ViewMode: StoryObj<typeof meta> = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.click(canvas.getByRole('button', { name: '2D' }))
    await expect(canvas.getByRole('button', { name: '2D' })).toHaveAttribute('aria-pressed', 'true')
    await expect(canvas.getByRole('button', { name: '3D' })).toHaveAttribute(
      'aria-pressed',
      'false',
    )
  },
}
