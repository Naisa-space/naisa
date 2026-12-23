import type { Meta, StoryObj } from '@storybook/vue3-vite'
import { expect, userEvent, waitFor, within } from 'storybook/test'
import { provide, ref } from 'vue'
import { createMemoryHistory, createRouter, routerKey } from 'vue-router'

import { loginPrompt, requestLogin } from './loginPrompt'
import LoginPromptHost from './LoginPromptHost.vue'

/** 로그인 화면으로 가는지 보려고 스토리 안에서만 쓰는 라우터 */
function storyRouter() {
  const empty = { template: '<div />' }
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: empty },
      { path: '/login', name: 'login', component: empty },
    ],
  })
}

const meta = {
  title: '공통/LoginPromptHost',
  render: (args) => ({
    components: { LoginPromptHost },
    setup: () => {
      const router = storyRouter()
      const path = ref('/')
      router.afterEach((to) => {
        path.value = to.fullPath
      })
      void router.push('/')
      provide(routerKey, router)
      requestLogin('/mypage', args.reason)
      return { path }
    },
    template: '<div><LoginPromptHost /><p data-testid="route">{{ path }}</p></div>',
  }),
  args: { reason: 'anonymous' as 'anonymous' | 'error' },
} satisfies Meta<{ reason: 'anonymous' | 'error' }>

export default meta
type Story = StoryObj<typeof meta>
const page = () => within(document.body)

export const GoToLogin: Story = {
  play: async ({ canvasElement }) => {
    const dialog = await page().findByRole('dialog', { name: '로그인이 필요해요' })
    await expect(within(dialog).getByText('해당 기능을 이용하려면 로그인을 진행해 주세요.')).toBeVisible()

    await userEvent.click(within(dialog).getByRole('button', { name: '로그인 하러 가기' }))
    await waitFor(() =>
      expect(within(canvasElement).getByTestId('route')).toHaveTextContent('/login?next=/mypage'),
    )
    await expect(loginPrompt.value).toBeUndefined()
  },
}

export const Close: Story = {
  play: async ({ canvasElement }) => {
    const dialog = await page().findByRole('dialog', { name: '로그인이 필요해요' })
    await userEvent.click(within(dialog).getByRole('button', { name: '나중에 할게요' }))
    await waitFor(() => expect(loginPrompt.value).toBeUndefined())
    await expect(within(canvasElement).getByTestId('route')).toHaveTextContent(/^\/$/)
  },
}

export const AuthUnavailable: Story = {
  args: { reason: 'error' },
  play: async () => {
    const dialog = await page().findByRole('dialog', { name: '로그인이 필요해요' })
    await expect(
      within(dialog).getByText('로그인 상태를 확인하지 못했어요. 로그인 화면에서 다시 시도해 주세요.'),
    ).toBeVisible()
  },
}
