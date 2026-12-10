import type { Meta, StoryObj } from '@storybook/vue3-vite'

import characterPlan from '../../assets/character-plan.webp'
import UiButton from '../button/UiButton.vue'
import UiEmptyState from './UiEmptyState.vue'

const meta = {
  title: '공통/EmptyState',
  component: UiEmptyState,
  args: {
    image: characterPlan,
    title: '아직 저장된 작업이 없어요',
    description: '새집 평면도를 등록하면 여기에 모아 둘게요.',
  },
  render: (args) => ({
    components: { UiButton, UiEmptyState },
    setup: () => ({ args }),
    template: '<UiEmptyState v-bind="args"><UiButton>새 평면도 등록</UiButton></UiEmptyState>',
  }),
} satisfies Meta<typeof UiEmptyState>

export default meta
export const Default: StoryObj<typeof meta> = {}
