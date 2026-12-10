import type { Meta, StoryObj } from '@storybook/vue3-vite'

import UiSkeleton from './UiSkeleton.vue'

const meta = {
  title: '공통/Skeleton',
  component: UiSkeleton,
  render: () => ({
    components: { UiSkeleton },
    template:
      '<div class="card-white-base w-72 p-4"><UiSkeleton class="h-36" /><UiSkeleton class="mt-4 h-5 w-2/3" /></div>',
  }),
} satisfies Meta<typeof UiSkeleton>

export default meta
export const Card: StoryObj<typeof meta> = {}
