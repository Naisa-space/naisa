import type { Meta, StoryObj } from '@storybook/vue3-vite'

import UiBadge from './UiBadge.vue'

const meta = { title: '공통/Badge', component: UiBadge } satisfies Meta<typeof UiBadge>
export default meta

export const AllVariants: StoryObj<typeof meta> = {
  render: () => ({
    components: { UiBadge },
    template: `
      <div class="flex flex-wrap gap-2">
        <UiBadge variant="owned">기존 가구</UiBadge>
        <UiBadge variant="planned">구매 예정</UiBadge>
        <UiBadge variant="disposal">처분 예정</UiBadge>
        <UiBadge variant="confirmed">확정</UiBadge>
        <UiBadge variant="role">소유자</UiBadge>
        <UiBadge variant="neutral">읽기 전용</UiBadge>
        <UiBadge variant="danger">충돌</UiBadge>
      </div>`,
  }),
}
