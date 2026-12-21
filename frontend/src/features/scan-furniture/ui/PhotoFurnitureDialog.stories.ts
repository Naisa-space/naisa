import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, waitFor, within } from 'storybook/test'
import { ref } from 'vue'

import type { FurnitureScan } from '../api/furnitureScanApi'
import PhotoFurnitureDialog from './PhotoFurnitureDialog.vue'

const onAdd = fn()

/** 브라우저에서 만든 작은 PNG 사진 */
async function photo(): Promise<File> {
  const canvas = document.createElement('canvas')
  canvas.width = 64
  canvas.height = 48
  const context = canvas.getContext('2d')!
  context.fillStyle = '#6f4e35'
  context.fillRect(8, 8, 48, 32)
  const blob = await new Promise<Blob>((resolve) =>
    canvas.toBlob((value) => resolve(value!), 'image/png'),
  )
  return new File([blob], 'sofa.png', { type: 'image/png' })
}

const pending: FurnitureScan = { id: 1, status: 'PENDING', spec: null, error: null, cached: false }
const sofa: FurnitureScan = {
  id: 1,
  status: 'DONE',
  cached: false,
  error: null,
  spec: {
    furniture: true,
    kind: 'sofa',
    width: 2100,
    depth: 900,
    height: 850,
    tone: 'darkwood',
    confidence: 'medium',
  },
}

const meta = {
  title: '가구 사진/PhotoFurnitureDialog',
  component: PhotoFurnitureDialog,
  args: {
    open: true,
    projectId: 7,
    scan: async () => pending,
    poll: async () => sofa,
  },
  beforeEach: () => {
    onAdd.mockClear()
  },
  render: (args) => ({
    components: { PhotoFurnitureDialog },
    setup: () => ({ args, open: ref(true), onAdd }),
    template: '<PhotoFurnitureDialog v-bind="args" v-model:open="open" @add="onAdd" />',
  }),
} satisfies Meta<typeof PhotoFurnitureDialog>

export default meta
type Story = StoryObj<typeof meta>

export const ReadsAndAdds: Story = {
  play: async ({ canvasElement }) => {
    const body = within(canvasElement.ownerDocument.body)
    await userEvent.upload(body.getByLabelText('가구 사진 고르기'), await photo())
    await waitFor(() => expect(body.getByText('AI가 읽은 결과')).toBeInTheDocument(), {
      timeout: 5000,
    })
    await expect(body.getByText('확인해 주세요')).toBeInTheDocument()
    await expect(body.getByRole('combobox', { name: '종류' })).toHaveTextContent('3인용 소파')
    await expect(body.getByLabelText('짙은 나무')).toBeChecked()

    // 사용자가 고친 값으로 넣는다.
    const width = body.getByLabelText('폭(mm)')
    await userEvent.clear(width)
    await userEvent.type(width, '1900')
    await userEvent.click(body.getByLabelText('그레이'))
    await userEvent.click(body.getByRole('button', { name: '배치에 추가' }))
    await expect(onAdd).toHaveBeenCalledWith({
      kind: 'sofa',
      name: '3인용 소파',
      width: 1900,
      depth: 900,
      height: 850,
      tone: 'gray',
    })
  },
}

export const RejectsBadSizes: Story = {
  play: async ({ canvasElement }) => {
    const body = within(canvasElement.ownerDocument.body)
    await userEvent.upload(body.getByLabelText('가구 사진 고르기'), await photo())
    await waitFor(() => expect(body.getByText('AI가 읽은 결과')).toBeInTheDocument(), {
      timeout: 5000,
    })
    const height = body.getByLabelText('높이(mm)')
    await userEvent.clear(height)
    await userEvent.type(height, '9000')
    await expect(body.getByRole('alert')).toHaveTextContent('5~2,500mm')
    await expect(body.getByRole('button', { name: '배치에 추가' })).toBeDisabled()
  },
}

export const ShowsWhyItFailed: Story = {
  args: {
    poll: async () => ({
      ...pending,
      status: 'FAILED',
      error: '사진에서 가구를 읽지 못했어요. 가구가 잘 보이게 다시 찍어 주세요.',
    }),
  },
  play: async ({ canvasElement }) => {
    const body = within(canvasElement.ownerDocument.body)
    await userEvent.upload(body.getByLabelText('가구 사진 고르기'), await photo())
    await waitFor(() => expect(body.getByText(/가구가 잘 보이게 다시 찍어/)).toBeInTheDocument(), {
      timeout: 5000,
    })
    // 다시 고를 수 있다.
    await expect(body.getByLabelText('가구 사진 고르기')).toBeInTheDocument()
  },
}

export const NotFurniture: Story = {
  args: {
    poll: async () => ({
      ...sofa,
      spec: { ...sofa.spec!, furniture: false, kind: 'box', confidence: 'low' },
    }),
  },
  play: async ({ canvasElement }) => {
    const body = within(canvasElement.ownerDocument.body)
    await userEvent.upload(body.getByLabelText('가구 사진 고르기'), await photo())
    await waitFor(() => expect(body.getByText(/가구를 찾지 못해 상자로/)).toBeInTheDocument(), {
      timeout: 5000,
    })
    await expect(body.getByText('잘 모르겠어요')).toBeInTheDocument()
  },
}
