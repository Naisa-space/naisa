import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, within } from 'storybook/test'
import WithdrawAccount from './WithdrawAccount.vue'

const meta = {
  title: '회원/WithdrawAccount',
  component: WithdrawAccount,
  args: { displayName: '나이사', submit: fn(async () => undefined), onWithdrawn: fn() },
} satisfies Meta<typeof WithdrawAccount>
export default meta
type Story = StoryObj<typeof meta>

export const ExactConfirmation: Story = {
  play: async ({ canvasElement, args }) => {
    const canvas = within(canvasElement)
    await userEvent.click(canvas.getByRole('button', { name: '회원탈퇴' }))
    await expect(args.submit).not.toHaveBeenCalled()
    const field = canvas.getByLabelText('탈퇴 확인 문구')
    const confirm = canvas.getByRole('button', { name: '탈퇴 확정' })
    for (const text of ['나이사 탈퇴하겠습니다', '나이사  탈퇴하겠습니다.', '다른이름 탈퇴하겠습니다.', '나이사 탈퇴하겠습니다. ']) {
      await userEvent.clear(field)
      await userEvent.type(field, text)
      await expect(confirm).toBeDisabled()
    }
    await userEvent.clear(field)
    await userEvent.type(field, '나이사 탈퇴하겠습니다.')
    await expect(confirm).toBeEnabled()
    await userEvent.click(canvas.getByRole('button', { name: '취소' }))
    await userEvent.click(canvas.getByRole('button', { name: '회원탈퇴' }))
    await expect(field).toHaveValue('')
    await userEvent.type(field, '나이사 탈퇴하겠습니다.')
    await userEvent.click(canvas.getByRole('button', { name: '닫기' }))
    await userEvent.click(canvas.getByRole('button', { name: '회원탈퇴' }))
    await expect(field).toHaveValue('')
    await userEvent.type(field, '나이사 탈퇴하겠습니다.')
    await userEvent.click(confirm)
    await expect(args.submit).toHaveBeenCalledTimes(1)
    await expect(args.submit).toHaveBeenCalledWith('나이사 탈퇴하겠습니다.')
    await expect(args.onWithdrawn).toHaveBeenCalledTimes(1)
  },
}

export const FailedRequest: Story = {
  args: { submit: fn(async () => { throw new Error('network') }) },
  play: async ({ canvasElement, args }) => {
    const canvas = within(canvasElement)
    await userEvent.click(canvas.getByRole('button', { name: '회원탈퇴' }))
    await userEvent.type(canvas.getByLabelText('탈퇴 확인 문구'), '나이사 탈퇴하겠습니다.')
    await userEvent.click(canvas.getByRole('button', { name: '탈퇴 확정' }))
    await expect(await canvas.findByText('탈퇴하지 못했어요. 잠시 후 다시 시도해 주세요.')).toBeVisible()
    await expect(canvas.getByLabelText('탈퇴 확인 문구')).toHaveValue('나이사 탈퇴하겠습니다.')
    await expect(args.onWithdrawn).not.toHaveBeenCalled()
  },
}
