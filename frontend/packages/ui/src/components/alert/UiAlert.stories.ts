import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, within } from 'storybook/test'

import UiButton from '../button/UiButton.vue'
import UiAlert from './UiAlert.vue'

const meta = { title: '공통/Alert', component: UiAlert } satisfies Meta<typeof UiAlert>
export default meta
type Story = StoryObj<typeof meta>

export const AllVariants: Story = {
  render: () => ({
    components: { UiAlert },
    template: `
      <div class="flex max-w-md flex-col gap-2">
        <UiAlert variant="success">견적 요청을 보냈어요.</UiAlert>
        <UiAlert variant="warning">방문이 열리는 자리와 가까워요.</UiAlert>
        <UiAlert variant="danger">02 침대와 겹쳐요.</UiAlert>
        <UiAlert variant="info">읽기 전용 배치도예요.</UiAlert>
      </div>`,
  }),
}

export const SaveFailed: Story = {
  render: () => ({
    components: { UiAlert, UiButton },
    template: `
      <UiAlert variant="danger">저장하지 못했어요
        <template #action><UiButton variant="dangerline" size="sm">다시 시도</UiButton></template>
      </UiAlert>`,
  }),
  play: async ({ canvasElement }) => {
    const alert = within(canvasElement).getByRole('alert')
    await expect(within(alert).getByRole('button', { name: '다시 시도' })).toBeEnabled()
  },
}
