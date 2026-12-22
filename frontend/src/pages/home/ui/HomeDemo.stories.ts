import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, userEvent, within } from 'storybook/test'

import HomeDemo from './HomeDemo.vue'

const meta = {
  title: '메인/HomeDemo',
  component: HomeDemo,
} satisfies Meta<typeof HomeDemo>

export default meta
type Story = StoryObj<typeof meta>

/** 끌기 대신 단추로도 카드를 도면에 놓고, 다시 카드로 뺄 수 있다. */
export const PlaceAndTakeBack: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const cards = () => canvas.getAllByRole('button', { name: '놓기' })
    await expect(cards()).toHaveLength(4)
    await expect(canvas.getByRole('status')).toHaveTextContent('겹치거나 문을 막는 가구')

    await userEvent.click(cards()[0]!)
    await expect(cards()).toHaveLength(3)
    await expect(canvas.getByText(/책상/)).toBeInTheDocument()

    await userEvent.click(canvas.getByRole('button', { name: '빼기' }))
    await expect(cards()).toHaveLength(4)

    await userEvent.click(canvas.getByRole('button', { name: '확대' }))
    await userEvent.click(canvas.getByRole('button', { name: '전체 보기' }))

    await userEvent.click(canvas.getByRole('button', { name: '처음 상태로' }))
    await expect(cards()).toHaveLength(4)
  },
}
