import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, userEvent, waitFor, within } from 'storybook/test'

import homeIcon from '../../assets/nav-home.webp'
import UiIconNav from './UiIconNav.vue'

const meta = {
  title: '공통/IconNav',
  component: UiIconNav,
  args: { src: homeIcon, label: 'home', active: false },
  render: (args) => ({
    components: { UiIconNav },
    setup: () => ({ args }),
    template:
      '<div class="p-6"><button class="group rounded-card" :aria-label="args.label"><UiIconNav v-bind="args" /></button></div>',
  }),
} satisfies Meta<typeof UiIconNav>

export default meta
type Story = StoryObj<typeof meta>

export const Default: Story = {}
export const Active: Story = { args: { active: true } }

export const NameOnFocus: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const tooltip = canvas.getByText('home')
    await expect(getComputedStyle(tooltip).opacity).toBe('0')
    await userEvent.tab()
    await expect(canvas.getByRole('button', { name: 'home' })).toHaveFocus()
    await waitFor(() => expect(getComputedStyle(tooltip).opacity).toBe('1'))
  },
}
