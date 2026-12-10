import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fireEvent, fn, userEvent, waitFor, within } from 'storybook/test'
import { ref } from 'vue'

import type { Workspace } from '@/entities/workspace'

import FloorPlanModal from './FloorPlanModal.vue'

const onComplete = fn()
const workspace: Workspace = {
  id: 'story',
  name: '새 워크스페이스',
  createdAt: '2026-12-10T00:00:00.000Z',
  updatedAt: '2026-12-10T00:00:00.000Z',
  rooms: [],
  furniture: [],
}

const meta = {
  title: '평면도 등록/FloorPlanModal',
  component: FloorPlanModal,
  args: { workspace, open: true },
  beforeEach: () => {
    onComplete.mockClear()
  },
  render: ({ workspace }) => ({
    components: { FloorPlanModal },
    setup: () => ({ workspace, open: ref(true), onComplete }),
    template:
      '<FloorPlanModal v-model:open="open" :workspace="workspace" @complete="onComplete" />',
  }),
} satisfies Meta<typeof FloorPlanModal>

export default meta
type Story = StoryObj<typeof meta>

/** 800 × 600px. 방 안쪽이 (100, 100)~(700, 500)인 평면도 */
async function createPlanFile() {
  const canvas = document.createElement('canvas')
  canvas.width = 800
  canvas.height = 600
  const context = canvas.getContext('2d')!
  context.fillStyle = 'white'
  context.fillRect(0, 0, 800, 600)
  context.lineWidth = 10
  context.strokeRect(95, 95, 610, 410)
  const blob = await new Promise<Blob>((resolve) => canvas.toBlob((value) => resolve(value!)))
  return new File([blob], 'plan.png', { type: 'image/png' })
}

async function drag(target: Element, from: [number, number], to: [number, number]) {
  const rect = target.getBoundingClientRect()
  const at = ([x, y]: [number, number]) => ({
    pointerId: 1,
    button: 0,
    clientX: rect.left + (x / 800) * rect.width,
    clientY: rect.top + (y / 600) * rect.height,
  })
  // 만들어 낸 이벤트에는 실제 포인터가 없어 캡처할 수 없다.
  target.setPointerCapture = () => undefined
  await fireEvent.pointerDown(target, at(from))
  await fireEvent.pointerMove(target, at(to))
  await fireEvent.pointerUp(target, at(to))
}

export const RequiredInput: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.click(canvas.getByRole('button', { name: '다음' }))
    await expect(canvas.getByLabelText('워크스페이스 이름')).toBeInvalid()
    await expect(canvas.getByText('평면도 이미지를 골라 주세요.')).toBeVisible()
  },
}

export const BrokenImage: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.type(canvas.getByLabelText('워크스페이스 이름'), '우리 새집')
    const broken = new File(['not an image'], 'plan.png', { type: 'image/png' })
    await userEvent.upload(canvas.getByLabelText('평면도 이미지'), broken)
    await expect(await canvas.findByText(/이미지를 열 수 없어요/)).toBeVisible()
    await expect(canvas.getByLabelText('워크스페이스 이름')).toHaveValue('우리 새집')
  },
}

export const RegisterPlan: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.type(canvas.getByLabelText('워크스페이스 이름'), '우리 새집')
    await userEvent.upload(canvas.getByLabelText('평면도 이미지'), await createPlanFile())
    await canvas.findByAltText('선택한 평면도')
    await userEvent.click(canvas.getByRole('button', { name: '다음' }))

    // 600px = 6000mm
    await drag(canvas.getByRole('img', { name: /기준 길이/ }), [100, 100], [700, 100])
    await userEvent.type(canvas.getByLabelText('선의 실제 길이(mm)'), '6000')
    await userEvent.click(canvas.getByRole('button', { name: '다음' }))

    await userEvent.click(canvas.getByRole('button', { name: '3D 워크스페이스 열기' }))
    await expect(canvas.getByText('방을 하나 이상 그려 주세요.')).toBeVisible()

    const plan = canvas.getByRole('img', { name: /방과 문/ })
    await drag(plan, [100, 100], [700, 500])
    await userEvent.click(canvas.getByRole('button', { name: '문' }))
    await drag(plan, [300, 500], [300, 500])
    await expect(canvas.getByLabelText('문 · 아래쪽 벽 폭(mm)')).toHaveValue(900)

    await userEvent.click(canvas.getByRole('button', { name: '3D 워크스페이스 열기' }))
    await waitFor(() => expect(onComplete).toHaveBeenCalled())
    const { name, rooms, floorPlan } = onComplete.mock.calls[0]![0]
    await expect(name).toBe('우리 새집')
    await expect(Math.abs(floorPlan.width - 8000)).toBeLessThan(60)
    await expect(Math.abs(rooms[0].width - 6000)).toBeLessThan(60)
    await expect(Math.abs(rooms[0].depth - 4000)).toBeLessThan(60)
    await expect(rooms[0].openings).toHaveLength(1)
  },
}

export const EditWithoutImage: Story = {
  args: {
    workspace: {
      ...workspace,
      floorPlan: { imageId: 'missing', width: 8000, depth: 6000 },
      rooms: [
        {
          id: 'room',
          name: '거실',
          x: 1000,
          z: 1000,
          width: 4000,
          depth: 3000,
          height: 2300,
          openings: [{ type: 'window', wall: 'north', offset: 1000, width: 1800 }],
        },
      ],
    },
  },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await expect(await canvas.findByText(/평면도 이미지를 찾지 못했어요/)).toBeVisible()
    const width = canvas.getByLabelText('가로(mm)')
    await userEvent.clear(width)
    await userEvent.click(canvas.getByRole('button', { name: '수정한 구조 적용하기' }))
    await expect(onComplete).not.toHaveBeenCalled()
    await userEvent.type(width, '4500')
    await userEvent.click(canvas.getByRole('button', { name: '수정한 구조 적용하기' }))
    await expect(onComplete).toHaveBeenCalledWith(
      expect.objectContaining({ rooms: [expect.objectContaining({ width: 4500 })] }),
    )
  },
}
