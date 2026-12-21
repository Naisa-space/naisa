import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { createPinia, setActivePinia } from 'pinia'
import { expect, userEvent, waitFor, within } from 'storybook/test'
import { ref } from 'vue'

import { useLayoutEditorStore } from '../model/layoutEditorStore'
import RenameRoomModal from './RenameRoomModal.vue'

/** 평면도에서 '방1'(종류 방)로 인식한 방 하나 */
function openEditor() {
  setActivePinia(createPinia())
  const editor = useLayoutEditorStore()
  editor.openNew()
  editor.saveRoom({
    name: '방1',
    width: 3000,
    depth: 3000,
    height: 2300,
    door: 'south',
    window: 'north',
  })
  return editor
}

const meta = {
  title: '배치 편집/RenameRoomModal',
  render: () => ({
    components: { RenameRoomModal },
    setup: () => {
      const editor = openEditor()
      return { editor, open: ref(true) }
    },
    template:
      '<RenameRoomModal v-model:open="open" :room="editor.rooms[0]" /><output>{{ editor.rooms[0].name }}</output>',
  }),
} satisfies Meta

export default meta
type Story = StoryObj<typeof meta>
const page = () => within(document.body)

export const Rename: Story = {
  play: async ({ canvasElement }) => {
    const field = await page().findByLabelText('방 이름')
    await expect(field).toHaveValue('방1')
    await expect(field).toHaveAttribute('placeholder', '방 이름을 입력해 주세요')
    await expect(page().getByText('원래 공간: 방')).toBeVisible()

    await userEvent.clear(field)
    await userEvent.click(page().getByRole('button', { name: '바꾸기' }))
    await expect(page().getByText('방 이름을 입력해 주세요', { selector: 'p' })).toBeVisible()

    await userEvent.type(field, '아이 방')
    await userEvent.click(page().getByRole('button', { name: '바꾸기' }))
    await waitFor(() => expect(within(canvasElement).getByText('아이 방')).toBeVisible())
  },
}
