import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, within } from 'storybook/test'

import { findLivingIssues, type Room } from '@/entities/workspace'

import LivingSection from './LivingSection.vue'

const onOutlets = fn()

/** 남쪽·동쪽에 문이 있는 거실. 선반이 남쪽 문과 동쪽 문 사이를 막는다. */
const room: Room = {
  id: 'living',
  name: '거실',
  x: 0,
  z: 0,
  width: 4000,
  depth: 3000,
  height: 2300,
  openings: [
    { type: 'door', wall: 'south', offset: 1500, width: 900 },
    { type: 'door', wall: 'east', offset: 1000, width: 900 },
  ],
  outlets: [{ wall: 'north', offset: 200 }],
}
const blocked = findLivingIssues({
  rooms: [room],
  furniture: [
    {
      id: 'shelf',
      number: 1,
      kind: 'shelf',
      name: '선반',
      status: 'OWNED',
      width: 4000,
      depth: 400,
      height: 1800,
      x: 2000,
      z: 2200,
      rotation: 0,
    },
  ],
})

const meta = {
  title: '배치 편집/LivingSection',
  component: LivingSection,
  args: { rooms: [room], report: blocked, readOnly: false, showPaths: false },
  beforeEach: () => {
    onOutlets.mockClear()
  },
  render: (args) => ({
    components: { LivingSection },
    setup: () => ({ args, onOutlets }),
    template: '<LivingSection v-bind="args" v-model:show-paths="args.showPaths" @outlets="onOutlets" />',
  }),
} satisfies Meta<typeof LivingSection>

export default meta
type Story = StoryObj<typeof meta>

export const Blocked: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByText(/거실: 남쪽 문에서 동쪽 문으로 지나갈 길이 없어요/)).toBeInTheDocument()
    await userEvent.click(canvas.getByRole('button', { name: /추가/ }))
    await expect(onOutlets).toHaveBeenCalledWith('living', [
      { wall: 'north', offset: 200 },
      { wall: 'north', offset: 2000 },
    ])
  },
}

export const Clear: Story = {
  args: { report: findLivingIssues({ rooms: [room], furniture: [] }) },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByText('모든 방에서 문과 문 사이로 지나갈 수 있어요.')).toBeInTheDocument()
  },
}

export const ViewOnly: Story = {
  args: { readOnly: true },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByRole('button', { name: /추가/ })).toBeDisabled()
    await expect(canvas.getByRole('button', { name: '거실 콘센트 1 삭제' })).toBeDisabled()
  },
}
