import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, fn, userEvent, within } from 'storybook/test'

import MibtOnboardingIntro from './MibtOnboardingIntro.vue'

const meta = {
  title: 'MIBT/MibtOnboardingIntro',
  component: MibtOnboardingIntro,
  args: { onStart: fn(), onSkip: fn() },
  decorators: [() => ({ template: '<div class="bg-wall-ivory p-8"><story /></div>' })],
} satisfies Meta<typeof MibtOnboardingIntro>

export default meta
type Story = StoryObj<typeof meta>

export const Default: Story = {
  play: async ({ canvasElement, args }) => {
    const canvas = within(canvasElement)
    await expect(canvas.getByRole('heading', { level: 1 })).toHaveTextContent('먼저 내 공간 취향을 알아볼까요?')
    const gallery = canvas.getByRole('region', { name: '12가지 MIBT 유형 미리 보기' })
    await expect(within(gallery).getAllByRole('listitem')).toHaveLength(12)
    await expect(canvas.getByText('약 2분')).toBeVisible()

    await userEvent.click(canvas.getByRole('button', { name: '내 취향 찾으러 가기' }))
    await expect(args.onStart).toHaveBeenCalledOnce()
    await userEvent.click(canvas.getByRole('button', { name: '다음에 할게요' }))
    await expect(args.onSkip).toHaveBeenCalledOnce()
  },
}

export const SkipFailed: Story = {
  args: { errorMessage: '건너뛰기 상태를 저장하지 못했어요. 다시 시도해 주세요.' },
  play: async ({ canvasElement }) => {
    await expect(within(canvasElement).getByText('건너뛰기 상태를 저장하지 못했어요. 다시 시도해 주세요.')).toBeVisible()
  },
}
