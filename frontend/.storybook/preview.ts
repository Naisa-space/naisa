import type { Preview } from '@storybook/vue3-vite'

import '@naisa/ui/styles.css'

const preview: Preview = {
  tags: ['autodocs'],
  parameters: {
    // 접근성 위반이 있으면 스토리 테스트를 실패시킨다.
    a11y: { test: 'error' },
    controls: { expanded: true },
  },
}

export default preview
