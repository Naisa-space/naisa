import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, waitFor, within } from 'storybook/test'

import type { SignupResult } from '../model/types'
import SignupForm from './SignupForm.vue'

const meta = {
  title: '회원가입/SignupForm',
  component: SignupForm,
  args: { submit: fn(async (): Promise<SignupResult> => 'ok') },
  decorators: [() => ({ template: '<div class="max-w-md p-6"><story /></div>' })],
} satisfies Meta<typeof SignupForm>

export default meta
type Story = StoryObj<typeof meta>

const ruleItem = (canvas: ReturnType<typeof within>, label: string) =>
  canvas.getByText(label).closest('li') as HTMLElement

export const Empty: Story = {}

export const PasswordChecklistUpdatesLive: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    const password = canvas.getByLabelText('비밀번호')
    await expect(ruleItem(canvas, '영문 3자 이상')).toHaveAttribute('data-met', 'false')

    await userEvent.type(password, 'ab')
    await expect(ruleItem(canvas, '영문 3자 이상')).toHaveAttribute('data-met', 'false')
    await userEvent.type(password, 'c')
    await expect(ruleItem(canvas, '영문 3자 이상')).toHaveAttribute('data-met', 'true')
    await expect(ruleItem(canvas, '숫자 포함')).toHaveAttribute('data-met', 'false')

    await userEvent.type(password, '12345!')
    for (const label of ['8~64자', '영문 3자 이상', '숫자 포함', '특수문자 포함', '공백 없음']) {
      await expect(ruleItem(canvas, label)).toHaveAttribute('data-met', 'true')
    }
  },
}

export const ShowsFieldErrorsOnSubmit: Story = {
  play: async ({ canvasElement, args }) => {
    const canvas = within(canvasElement)
    await userEvent.click(canvas.getByRole('button', { name: '회원가입' }))
    await expect(canvas.getByText('아이디를 입력해 주세요.')).toBeVisible()
    await expect(canvas.getByText('비밀번호를 입력해 주세요.')).toBeVisible()
    await expect(canvas.getByText('비밀번호를 한 번 더 입력해 주세요.')).toBeVisible()
    await expect(canvas.getByLabelText('아이디')).toHaveFocus()

    await userEvent.type(canvas.getByLabelText('아이디'), 'Ab')
    await expect(canvas.getByText(/입력 형식이 맞지 않아요/)).toBeVisible()
    await userEvent.type(canvas.getByLabelText('비밀번호'), 'abc')
    await expect(canvas.getByText('비밀번호 조건을 확인해 주세요.')).toBeVisible()
    await userEvent.type(canvas.getByLabelText('비밀번호 확인'), 'abd')
    await expect(canvas.getByText('비밀번호가 일치하지 않아요. 다시 확인해 주세요.')).toBeVisible()
    await expect(args.submit).not.toHaveBeenCalled()
  },
}

export const SubmitsValidInput: Story = {
  play: async ({ canvasElement, args }) => {
    const canvas = within(canvasElement)
    await userEvent.type(canvas.getByLabelText('아이디'), 'naisa01')
    await userEvent.type(canvas.getByLabelText('비밀번호'), 'abc12345!')
    await userEvent.type(canvas.getByLabelText('비밀번호 확인'), 'abc12345!')
    await userEvent.click(canvas.getByRole('button', { name: '회원가입' }))
    await waitFor(() => expect(args.submit).toHaveBeenCalledWith('naisa01', 'abc12345!'))
    await expect(canvas.queryByText(/입력해 주세요\.|확인해 주세요\./)).toBeNull()
  },
}

export const LoginIdTaken: Story = {
  args: { submit: fn(async (): Promise<SignupResult> => 'taken') },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.type(canvas.getByLabelText('아이디'), 'naisa01')
    await userEvent.type(canvas.getByLabelText('비밀번호'), 'abc12345!')
    await userEvent.type(canvas.getByLabelText('비밀번호 확인'), 'abc12345!')
    await userEvent.click(canvas.getByRole('button', { name: '회원가입' }))
    await expect(await canvas.findByText('이미 사용 중인 아이디예요. 다른 아이디를 입력해 주세요.')).toBeVisible()
    await expect(canvas.getByLabelText('아이디')).toHaveFocus()

    await userEvent.type(canvas.getByLabelText('아이디'), '2')
    await expect(canvas.queryByText(/이미 사용 중인 아이디/)).toBeNull()
  },
}

export const RequestFailed: Story = {
  args: { submit: fn(async (): Promise<SignupResult> => 'failed') },
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.type(canvas.getByLabelText('아이디'), 'naisa01')
    await userEvent.type(canvas.getByLabelText('비밀번호'), 'abc12345!')
    await userEvent.type(canvas.getByLabelText('비밀번호 확인'), 'abc12345!')
    await userEvent.click(canvas.getByRole('button', { name: '회원가입' }))
    await expect(await canvas.findByText('회원가입하지 못했어요. 잠시 후 다시 시도해 주세요.')).toBeVisible()
  },
}

export const RevealPasswords: Story = {
  play: async ({ canvasElement }) => {
    const canvas = within(canvasElement)
    await userEvent.type(canvas.getByLabelText('비밀번호'), 'abc12345!')
    await userEvent.type(canvas.getByLabelText('비밀번호 확인'), 'abc12345!')
    await expect(canvas.getByLabelText('비밀번호')).toHaveAttribute('type', 'password')

    await userEvent.click(canvas.getByRole('button', { name: '비밀번호 보기' }))
    await expect(canvas.getByLabelText('비밀번호')).toHaveAttribute('type', 'text')
    // 두 칸은 따로 켜고 끈다.
    await expect(canvas.getByLabelText('비밀번호 확인')).toHaveAttribute('type', 'password')
    await userEvent.click(canvas.getByRole('button', { name: '비밀번호 확인 보기' }))
    await expect(canvas.getByLabelText('비밀번호 확인')).toHaveAttribute('type', 'text')
  },
}
