import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, within } from 'storybook/test'

import ChatTabs from './ChatTabs.vue'

const meta = {
  title: '워크스페이스 패널/ChatTabs',
  component: ChatTabs,
  // 이야기에는 탭이 가리키는 패널이 없어 id 연결을 끈다.
  args: { active: 'general', projectEnabled: false, ids: false, onSelect: fn() },
} satisfies Meta<typeof ChatTabs>

export default meta
type Story = StoryObj<typeof meta>

export const OutsideWorkspace: Story = {
  play: async ({ canvasElement, args }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByRole('tab', { name: '일반' })).toHaveAttribute('aria-selected', 'true')
    const project = canvas.getByRole('tab', { name: '프로젝트' })
    await expect(project).toHaveAttribute('aria-disabled', 'true')
    await userEvent.hover(project)
    await expect(within(document.body).getByText(/워크스페이스에 들어가서 이용해 주세요/)).toBeInTheDocument()
    await expect(canvas.getByText(/워크스페이스에 들어가면/)).toBeInTheDocument()
    await userEvent.click(project)
    await expect(args.onSelect).not.toHaveBeenCalled()
  },
}

export const InWorkspace: Story = {
  args: { active: 'project', projectEnabled: true },
  play: async ({ canvasElement, args }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByRole('tab', { name: '프로젝트' })).toHaveAttribute('aria-selected', 'true')
    await expect(canvas.queryByText(/워크스페이스에 들어가면/)).toBeNull()
    await userEvent.click(canvas.getByRole('tab', { name: '일반' }))
    await expect(args.onSelect).toHaveBeenCalledWith('general')
  },
}
