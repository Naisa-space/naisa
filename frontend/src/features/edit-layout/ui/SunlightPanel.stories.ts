import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { createPinia, setActivePinia } from 'pinia'
import { expect, fireEvent, userEvent, waitFor, within } from 'storybook/test'

import { useLayoutEditorStore } from '../model/layoutEditorStore'
import SunlightPanel from './SunlightPanel.vue'

/** 방 하나를 만들고 동지 낮의 서울로 채광 보기를 연다. */
function openEditor(minutes = 14 * 60) {
  setActivePinia(createPinia())
  const editor = useLayoutEditorStore()
  editor.openNew()
  editor.saveRoom({
    name: '거실',
    width: 4000,
    depth: 3000,
    height: 2300,
    door: 'south',
    window: 'south',
  })
  editor.toggleSunlight()
  editor.setSunlight({ day: '2026-12-21', minutes, regionId: 'seoul' })
  return editor
}

const meta = {
  title: '배치 편집/SunlightPanel',
  component: SunlightPanel,
  render: () => ({
    components: { SunlightPanel },
    setup: () => ({ editor: openEditor() }),
    template: '<SunlightPanel v-if="editor.sunlight" />',
  }),
} satisfies Meta<typeof SunlightPanel>

export default meta
type Story = StoryObj<typeof meta>

export const WinterAfternoon: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByText('해가 남서쪽 25° 높이에 있어요')).toBeInTheDocument()
    await expect(canvas.getByText(/일출 07:4\d · 일몰 17:1\d/)).toBeInTheDocument()
    await expect(canvas.getByRole('slider', { name: '시각' })).toHaveAttribute(
      'aria-valuetext',
      '14:00',
    )
  },
}

export const MovesToNight: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await fireEvent.input(canvas.getByRole('slider', { name: '시각' }), {
      target: { value: '1200' },
    })
    await expect(canvas.getByText('해가 졌어요')).toBeInTheDocument()
    await expect(canvas.getByText('20:00')).toBeInTheDocument()
  },
}

export const TurnsNorth: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await fireEvent.change(canvas.getByRole('slider', { name: '북쪽' }), {
      target: { value: '90' },
    })
    await expect(canvas.getByRole('slider', { name: '북쪽' })).toHaveAttribute(
      'aria-valuetext',
      '도면 위쪽에서 시계 방향 90도',
    )
    // 끝까지 본 뒤 재생하면 새벽부터 다시 흐른다.
    await fireEvent.input(canvas.getByRole('slider', { name: '시각' }), {
      target: { value: '1200' },
    })
    await userEvent.click(canvas.getByRole('button', { name: '하루 흐름 재생' }))
    await waitFor(() => expect(canvas.getByText(/^(05|06):\d\d$/)).toBeInTheDocument())
    await userEvent.click(canvas.getByRole('button', { name: '하루 흐름 멈추기' }))
  },
}
