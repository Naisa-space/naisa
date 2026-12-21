import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fireEvent, fn, userEvent, waitFor, within } from 'storybook/test'
import { ref } from 'vue'

import type { Page } from '@/entities/workspace'

import type { FloorPlanScan, ScannedLayout } from '../api/floorPlanScanApi'
import FloorPlanModal from './FloorPlanModal.vue'

const onComplete = fn()
/** 800 × 600px 도면에서 거실(100~500px)과 방(500~700px). 기준선 100px = 1000mm */
const LAYOUT: ScannedLayout = {
  plan: true,
  scale: { x1: 125, y1: 500, x2: 250, y2: 500, mm: 1000 },
  rooms: [
    {
      name: '거실',
      x: 125,
      y: 167,
      w: 500,
      h: 666,
      openings: [
        { type: 'window', wall: 'south', from: 200, to: 450, hinge: 'start', swing: 'in' },
      ],
    },
    {
      name: '방',
      x: 625,
      y: 167,
      w: 250,
      h: 400,
      openings: [{ type: 'door', wall: 'west', from: 400, to: 520, hinge: 'start', swing: 'in' }],
    },
  ],
}
const done = (layout: ScannedLayout | null, error: string | null = null): FloorPlanScan => ({
  id: 1,
  status: layout ? 'DONE' : 'FAILED',
  layout,
  error,
  cached: false,
})
const scan = fn(async () => done(LAYOUT))
const poll = fn(async () => done(LAYOUT))
const page: Page = { id: 'page', name: '페이지 1', wallpaper: 'ivory', rooms: [], furniture: [] }

const meta = {
  title: '평면도 등록/FloorPlanModal',
  component: FloorPlanModal,
  args: { workspaceId: 'story', page, open: true },
  beforeEach: () => {
    onComplete.mockClear()
    scan.mockReset().mockImplementation(async () => done(LAYOUT))
    poll.mockClear()
  },
  render: ({ workspaceId, page }) => ({
    components: { FloorPlanModal },
    setup: () => ({ workspaceId, page, open: ref(true), onComplete, scan, poll }),
    template:
      '<FloorPlanModal v-model:open="open" :workspace-id="workspaceId" :page="page" :scan="scan" :poll="poll" @complete="onComplete" />',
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
    await userEvent.click(canvas.getByRole('button', { name: 'AI로 인식하기' }))
    await expect(canvas.getByText('평면도 이미지를 골라 주세요.')).toBeVisible()
    await expect(scan).not.toHaveBeenCalled()
  },
}

export const RecognizePlan: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.upload(canvas.getByLabelText('평면도 이미지'), await createPlanFile())
    await canvas.findByAltText('선택한 평면도')
    await userEvent.click(canvas.getByRole('button', { name: 'AI로 인식하기' }))

    await expect(await canvas.findByText(/방 2개를 찾았어요/)).toBeVisible()
    await expect(scan).toHaveBeenCalledWith(
      expect.any(Number),
      expect.any(Blob),
      expect.objectContaining({ fresh: false }),
    )

    // 마음에 들지 않으면 알려 줄 점을 적어 다시 인식한다.
    await userEvent.type(canvas.getByLabelText('다시 인식할 때 알려 줄 점(선택)'), '욕실이 있어요')
    await userEvent.click(canvas.getByRole('button', { name: 'AI로 다시 인식' }))
    await expect(await canvas.findByText(/방 2개를 찾았어요/)).toBeVisible()
    await expect(scan).toHaveBeenLastCalledWith(
      expect.any(Number),
      expect.any(Blob),
      expect.objectContaining({ fresh: true, hint: '욕실이 있어요' }),
    )

    await userEvent.click(canvas.getByRole('button', { name: '3D 공간 만들기' }))
    await waitFor(() => expect(onComplete).toHaveBeenCalled())
    const { rooms, floorPlan } = onComplete.mock.calls[0]![0]
    // 800px × 10mm = 8000mm. 거실 중심선 400px = 4000mm에서 벽 두께 120mm를 뺀다.
    await expect(floorPlan.width).toBe(8000)
    await expect(rooms).toHaveLength(2)
    await expect(rooms[0].width).toBe(3880)
    await expect(rooms[1].x - (rooms[0].x + rooms[0].width)).toBe(120)
  },
}

export const RecognitionFailsThenRetry: Story = {
  play: async ({ canvasElement }) => {
    scan.mockImplementationOnce(async () =>
      done(null, '최근 24시간의 평면도 인식 한도를 모두 썼어요. 잠시 후 다시 시도해 주세요.'),
    )
    const canvas = within(canvasElement)
    await userEvent.upload(canvas.getByLabelText('평면도 이미지'), await createPlanFile())
    await canvas.findByAltText('선택한 평면도')
    await userEvent.click(canvas.getByRole('button', { name: 'AI로 인식하기' }))
    await expect(await canvas.findByText(/한도를 모두 썼어요/)).toBeVisible()
    await expect(canvas.queryByRole('button', { name: '직접 그리기' })).toBeNull()

    // 이미지 단계에 남아 같은 이미지로 다시 시도한다.
    await userEvent.click(canvas.getByRole('button', { name: 'AI로 인식하기' }))
    await expect(await canvas.findByText(/방 2개를 찾았어요/)).toBeVisible()
  },
}

export const BrokenImage: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const broken = new File(['not an image'], 'plan.png', { type: 'image/png' })
    await userEvent.upload(canvas.getByLabelText('평면도 이미지'), broken)
    await expect(await canvas.findByText(/이미지를 열 수 없어요/)).toBeVisible()
  },
}

/** AI가 방을 못 찾으면 기준 길이를 고치고 방을 직접 그린다. */
export const BackToEditedStructure: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.upload(canvas.getByLabelText('평면도 이미지'), await createPlanFile())
    await canvas.findByAltText('선택한 평면도')
    // 인식 전에는 돌아갈 구조가 없다.
    await expect(canvas.queryByRole('button', { name: '편집하던 구조로' })).toBeNull()
    await userEvent.click(canvas.getByRole('button', { name: 'AI로 인식하기' }))
    await canvas.findByText(/방 2개를 찾았어요/)

    // 이전을 두 번 눌러 이미지 단계로 가도 다시 인식하지 않고 편집하던 구조로 돌아간다.
    await userEvent.click(canvas.getByRole('button', { name: '이전' }))
    await userEvent.click(canvas.getByRole('button', { name: '이전' }))
    await canvas.findByAltText('선택한 평면도')
    await userEvent.click(canvas.getByRole('button', { name: '편집하던 구조로' }))
    await expect(await canvas.findByText(/방 2개를 찾았어요/)).toBeVisible()
    await expect(scan).toHaveBeenCalledTimes(1)

    // 다른 이미지를 고르면 예전 구조로는 돌아가지 않는다.
    await userEvent.click(canvas.getByRole('button', { name: '이전' }))
    await userEvent.click(canvas.getByRole('button', { name: '이전' }))
    await userEvent.upload(canvas.getByLabelText('평면도 이미지'), await createPlanFile())
    await waitFor(() =>
      expect(canvas.queryByRole('button', { name: '편집하던 구조로' })).toBeNull(),
    )
  },
}

export const FixScaleThenDrawRoom: Story = {
  play: async ({ canvasElement }) => {
    scan.mockImplementation(async () => done({ ...LAYOUT, rooms: [] }))
    const canvas = within(canvasElement)
    await userEvent.upload(canvas.getByLabelText('평면도 이미지'), await createPlanFile())
    await canvas.findByAltText('선택한 평면도')
    await userEvent.click(canvas.getByRole('button', { name: 'AI로 인식하기' }))
    await expect(await canvas.findByText(/방을 찾지 못했어요/)).toBeVisible()

    // AI가 고른 기준선(100px = 1000mm)을 600px = 6000mm로 고친다.
    await userEvent.click(canvas.getByRole('button', { name: '이전' }))
    await drag(canvas.getByRole('img', { name: /기준 길이/ }), [100, 100], [700, 100])
    await userEvent.clear(canvas.getByLabelText('선의 실제 길이(mm)'))
    await userEvent.type(canvas.getByLabelText('선의 실제 길이(mm)'), '6000')
    await userEvent.click(canvas.getByRole('button', { name: '다음' }))

    await userEvent.click(canvas.getByRole('button', { name: '3D 공간 만들기' }))
    await expect(canvas.getByText('방을 하나 이상 그려 주세요.')).toBeVisible()

    const plan = canvas.getByRole('img', { name: /방과 문/ })
    await drag(plan, [100, 100], [700, 500])
    await userEvent.click(canvas.getByRole('button', { name: '문' }))
    await drag(plan, [300, 500], [300, 500])
    await expect(canvas.getByLabelText('문 · 아래쪽 벽 폭(mm)')).toHaveValue(900)

    await userEvent.click(canvas.getByRole('button', { name: '3D 공간 만들기' }))
    await waitFor(() => expect(onComplete).toHaveBeenCalled())
    const { rooms, floorPlan } = onComplete.mock.calls[0]![0]
    await expect(Math.abs(floorPlan.width - 8000)).toBeLessThan(60)
    await expect(Math.abs(rooms[0].width - 6000)).toBeLessThan(60)
    await expect(Math.abs(rooms[0].depth - 4000)).toBeLessThan(60)
    await expect(rooms[0].openings).toHaveLength(1)
  },
}

export const EditWithoutImage: Story = {
  args: {
    page: {
      ...page,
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
