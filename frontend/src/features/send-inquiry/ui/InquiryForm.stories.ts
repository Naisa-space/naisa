import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, within } from 'storybook/test'

import type { InquiryResult } from '../model/types'
import InquiryForm from './InquiryForm.vue'

const meta = {
  title: '문의/InquiryForm',
  component: InquiryForm,
  args: { submit: fn(async (): Promise<InquiryResult> => 'ok') },
  decorators: [() => ({ template: '<div class="max-w-xl p-6"><story /></div>' })],
} satisfies Meta<typeof InquiryForm>

export default meta
type Story = StoryObj<typeof meta>

export const Empty: Story = {}

export const Attachments: Story = {
  args: { canAttach: true, workspaces: [{ id: 7, name: '새집' }], initialWorkspaceId: 7 },
  play: async ({ canvasElement, args }) => {
    const canvas = within(canvasElement)
    const photo = new File(['test image'], 'photo.png', { type: 'image/png' })
    await userEvent.upload(canvas.getByLabelText('사진 첨부 (선택)'), photo)
    await expect(canvas.getByAltText('첨부 사진 1 미리보기')).toBeVisible()
    await userEvent.click(canvas.getByRole('button', { name: '사진 1 제거' }))
    await expect(canvas.queryByAltText('첨부 사진 1 미리보기')).not.toBeInTheDocument()
    await userEvent.upload(canvas.getByLabelText('사진 첨부 (선택)'), photo)
    await userEvent.type(canvas.getByLabelText('제목'), '배치 확인')
    await userEvent.type(canvas.getByLabelText('내용'), '사진과 함께 문의해요')
    await userEvent.click(canvas.getByRole('button', { name: '문의 보내기' }))
    await expect(args.submit).toHaveBeenCalledWith(expect.objectContaining({ workspaceId: 7, photos: [photo] }))
  },
}

export const ShowsErrorsOnSubmit: Story = {
  play: async ({ canvasElement, args }) => {
    const canvas = within(canvasElement)
    await userEvent.click(canvas.getByRole('button', { name: '문의 보내기' }))
    await expect(canvas.getByText('제목을 입력해 주세요.')).toBeVisible()
    await expect(canvas.getByText('내용을 입력해 주세요.')).toBeVisible()
    await expect(canvas.getByLabelText('제목')).toHaveFocus()
    await userEvent.type(canvas.getByLabelText('답변 받을 이메일 (선택)'), 'nope')
    await expect(canvas.getByText(/이메일 형식이 맞지 않아요/)).toBeVisible()
    await expect(args.submit).not.toHaveBeenCalled()
  },
}

export const SubmitsChosenCategory: Story = {
  play: async ({ canvasElement, args }) => {
    const canvas = within(canvasElement)
    await userEvent.click(canvas.getByRole('button', { name: '오류 제보' }))
    await userEvent.type(canvas.getByLabelText('제목'), '3D가 안 보여요')
    await userEvent.type(canvas.getByLabelText('내용'), '크롬에서 하얀 화면이에요')
    await userEvent.click(canvas.getByRole('button', { name: '문의 보내기' }))
    await expect(args.submit).toHaveBeenCalledWith({
      category: 'BUG', title: '3D가 안 보여요', content: '크롬에서 하얀 화면이에요', email: '',
    })
  },
}

export const ShowsRateLimit: Story = {
  args: { submit: fn(async (): Promise<InquiryResult> => 'limited') },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.type(canvas.getByLabelText('제목'), '질문')
    await userEvent.type(canvas.getByLabelText('내용'), '내용')
    await userEvent.click(canvas.getByRole('button', { name: '문의 보내기' }))
    await expect(await canvas.findByText(/1시간 뒤에 다시 보내 주세요/)).toBeVisible()
  },
}
