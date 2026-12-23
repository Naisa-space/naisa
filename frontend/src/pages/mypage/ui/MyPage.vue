<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { ArrowUpRight, LayoutGrid, LogOut, Sparkles, Truck } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiTextField } from '@naisa/ui'

import { useAuthStore } from '@/entities/user'
import { useWorkspaceStore } from '@/entities/workspace'
import { updateProfile } from '@/features/edit-profile'
import { logout } from '@/features/logout'
import { WithdrawAccount } from '@/features/withdraw-account'
import { ApiClientError } from '@/shared/api'
import { BrandMark } from '@/shared/ui'

const router = useRouter()
const auth = useAuthStore()
const library = useWorkspaceStore()
void library.load()

const displayName = ref(auth.user?.displayName ?? '')
const saving = ref(false)
const loggingOut = ref(false)
const message = ref('')
const errorMessage = ref('')

watch(() => auth.user?.displayName, (value) => { if (!saving.value) displayName.value = value ?? '' })

/** 가입일을 2026. 12. 21. 형태로 보인다. */
const joinedAt = computed(() => {
  const value = auth.user?.createdAt
  return value ? value.slice(0, 10).replaceAll('-', '. ') + '.' : '-'
})
const mibt = computed(() => auth.user?.latestMibtResult ?? null)
/** 자주 가는 곳. 칸을 나눈 표처럼 한 줄로 둔다. */
const shortcuts = computed(() => [
  {
    to: '/work-spaces',
    icon: LayoutGrid,
    label: '워크스페이스',
    description:
      library.status === 'ready'
        ? `이 브라우저에 저장한 작업 ${library.items.length}개`
        : '프로젝트와 배치 작업',
  },
  { to: '/matches', icon: Truck, label: '업체 매칭 이력', description: '견적과 매칭 진행 상황' },
  {
    to: mibt.value ? `/mibt/results/${mibt.value.id}` : '/mibt',
    icon: Sparkles,
    label: 'MIBT 취향',
    description: mibt.value ? '최근 결과 보기' : '검사하고 취향 찾기',
  },
])

async function saveProfile(): Promise<void> {
  const name = displayName.value.trim()
  errorMessage.value = ''
  message.value = ''
  if (!name || name.length > 60) {
    errorMessage.value = '표시 이름은 1~60자로 입력해 주세요.'
    return
  }
  saving.value = true
  try {
    auth.setUser(await updateProfile(name))
    message.value = '내 정보를 저장했어요.'
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 401) {
      auth.clearAuth()
      await router.replace({ name: 'login', query: { next: '/mypage' } })
      return
    }
    errorMessage.value = error instanceof ApiClientError ? error.message : '저장하지 못했어요. 다시 시도해 주세요.'
  } finally {
    saving.value = false
  }
}

async function signOut(): Promise<void> {
  errorMessage.value = ''
  loggingOut.value = true
  try {
    await logout()
    auth.clearAuth()
    await router.replace('/')
  } catch (error) {
    if (error instanceof ApiClientError && error.status === 401) {
      auth.clearAuth()
      await router.replace('/')
      return
    }
    errorMessage.value = '로그아웃하지 못했어요. 잠시 후 다시 시도해 주세요.'
  } finally {
    loggingOut.value = false
  }
}

async function withdrawn(): Promise<void> {
  auth.clearAuth()
  await router.replace('/')
}
</script>

<template>
  <section aria-labelledby="mypage-title" class="mypage">
    <header class="mypage-head">
      <div class="flex items-center justify-center gap-2">
        <UiBadge variant="role">마이페이지</UiBadge>
        <span class="text-gray500-small">내 계정</span>
      </div>
      <h1 id="mypage-title" class="mypage-title">마이페이지</h1>
      <p class="text-gray700-sub">{{ auth.user?.displayName }}님의 이사 준비 공간이에요.</p>
    </header>

    <!-- 계정 요약: 진한 초록 띠 위에 이름·이메일·가입일과 캐릭터 -->
    <div class="profile-banner">
      <div class="min-w-0">
        <p class="banner-kicker">반가워요</p>
        <p class="banner-name">{{ auth.user?.displayName }}<span>님</span></p>
        <dl class="banner-meta">
          <div>
            <dt>카카오 이메일</dt>
            <dd>{{ auth.user?.email ?? '제공되지 않음' }}</dd>
          </div>
          <div>
            <dt>가입일</dt>
            <dd>{{ joinedAt }}</dd>
          </div>
        </dl>
      </div>
      <!-- 나이사 그림 로고를 흰 타일에 올려 둔다. -->
      <span class="banner-mark"><BrandMark :size="140" /></span>
    </div>

    <nav aria-label="바로 가기" class="shortcuts">
      <RouterLink v-for="item in shortcuts" :key="item.label" :to="item.to" class="shortcut">
        <component :is="item.icon" class="size-5 text-evergreen" aria-hidden="true" />
        <span class="min-w-0 flex-1">
          <span class="block font-bold text-black">{{ item.label }}</span>
          <span class="mt-0.5 block truncate text-xs text-gray700">{{ item.description }}</span>
        </span>
        <ArrowUpRight class="shortcut-arrow size-4" aria-hidden="true" />
      </RouterLink>
    </nav>

    <div class="mt-6 grid gap-6 lg:grid-cols-[1.2fr_1fr]">
      <section aria-labelledby="profile-title" class="panel">
        <h2 id="profile-title" class="text-black-h2">내 정보</h2>
        <p class="mt-1 text-gray500-small">보관함과 공동 작업에서 보이는 이름을 바꿀 수 있어요.</p>
        <form class="mt-6 grid gap-4" @submit.prevent="saveProfile">
          <UiTextField
            v-model="displayName"
            label="표시 이름"
            maxlength="60"
            autocomplete="nickname"
            :disabled="saving || loggingOut"
            :hint="`${displayName.length}/60`"
          />
          <div class="flex justify-end">
            <UiButton type="submit" :loading="saving" :disabled="loggingOut">변경사항 저장</UiButton>
          </div>
        </form>
        <UiAlert v-if="message" variant="success" class="mt-4">{{ message }}</UiAlert>
        <UiAlert v-if="errorMessage" variant="danger" class="mt-4">{{ errorMessage }}</UiAlert>
      </section>

      <section aria-labelledby="mibt-summary-title" class="panel flex flex-col">
        <h2 id="mibt-summary-title" class="text-black-h2">MIBT 인테리어 취향</h2>
        <template v-if="mibt">
          <div class="mibt-type">
            <p class="text-xs font-semibold text-evergreen">최근 유형</p>
            <p class="mt-1 text-2xl font-extrabold text-black">{{ mibt.type ?? '공동 대표 취향' }}</p>
            <p class="mt-2 text-gray500-small">
              완료 {{ new Date(mibt.completedAt).toLocaleString('ko-KR') }}
            </p>
          </div>
          <div class="mt-auto flex flex-wrap gap-2 pt-5">
            <RouterLink :to="`/mibt/results/${mibt.id}`" class="btn btn-md btn-evergreen-primary">
              최근 결과 보기
            </RouterLink>
            <RouterLink to="/mibt" class="btn btn-md btn-green50-secondary">다시 검사하기</RouterLink>
          </div>
        </template>
        <template v-else>
          <div class="mibt-type">
            <p class="text-gray700-sub">아직 완료한 검사가 없어요.</p>
            <p class="mt-1 text-gray500-small">취향을 알면 남이사가 배치를 추천할 때 반영해요.</p>
          </div>
          <div class="mt-auto pt-5">
            <RouterLink to="/mibt" class="btn btn-md btn-evergreen-primary">MIBT 검사 시작</RouterLink>
          </div>
        </template>
      </section>
    </div>

    <section aria-labelledby="account-title" class="panel account">
      <div>
        <h2 id="account-title" class="font-bold text-black">계정</h2>
        <p class="mt-0.5 text-gray500-small">이 기기에서 나이사 로그인을 끝내요.</p>
      </div>
      <UiButton variant="outline" :loading="loggingOut" :disabled="saving" @click="signOut">
        <LogOut class="size-4" aria-hidden="true" /> 로그아웃
      </UiButton>
    </section>
    <WithdrawAccount :display-name="auth.user?.displayName ?? ''" :disabled="saving || loggingOut" @withdrawn="withdrawn" />
  </section>
</template>

<style scoped>
.mypage {
  margin: 0 auto;
  max-width: 960px;
}
.mypage-head {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
  text-align: center;
}
.mypage-title {
  font-family: 'Wanted Sans Variable', 'Wanted Sans', 'Pretendard Variable', Pretendard, sans-serif;
  font-size: clamp(40px, 6vw, 72px);
  font-weight: 800;
  line-height: 1.05;
  letter-spacing: -0.04em;
  color: var(--color-black);
}
.profile-banner {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  margin-top: 40px;
  overflow: hidden;
  border-radius: 24px;
  background: #173f34;
  padding: 36px 40px;
  color: #ffffff;
}
.banner-kicker {
  display: inline-block;
  border-radius: 999px;
  background: #ffd94d;
  padding: 4px 12px;
  font-size: 12px;
  font-weight: 800;
  color: #173f34;
}
.banner-name {
  margin-top: 14px;
  font-size: clamp(28px, 4vw, 40px);
  font-weight: 800;
  letter-spacing: -0.02em;
  overflow-wrap: anywhere;
}
.banner-name span {
  margin-left: 4px;
  font-size: 0.6em;
  font-weight: 600;
  opacity: 0.75;
}
.banner-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 12px 32px;
  margin-top: 18px;
}
.banner-meta dt {
  font-size: 12px;
  opacity: 0.65;
}
.banner-meta dd {
  margin-top: 2px;
  font-size: 15px;
  font-weight: 600;
  overflow-wrap: anywhere;
}
.banner-mark {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 176px;
  height: 176px;
  border-radius: 36px;
  background: #ffffff;
  box-shadow: 0 10px 30px rgb(0 0 0 / 0.18);
}
/* 칸을 나눈 바로 가기 표 */
.shortcuts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  margin-top: 16px;
  overflow: hidden;
  border: 1px solid var(--color-black);
  border-radius: 16px;
  background: var(--color-white);
}
.shortcut {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 18px 20px;
  transition: background 0.15s ease;
}
.shortcut + .shortcut {
  border-left: 1px solid var(--color-black);
}
.shortcut:hover {
  background: var(--color-green50);
}
.shortcut-arrow {
  flex-shrink: 0;
  color: var(--color-gray500);
  transition: translate 0.15s ease;
}
.shortcut:hover .shortcut-arrow {
  translate: 2px -2px;
}
.panel {
  border: 1px solid var(--color-gray200);
  border-radius: 20px;
  background: var(--color-white);
  padding: 28px;
}
.mibt-type {
  margin-top: 16px;
  border-radius: 14px;
  background: var(--color-green50);
  padding: 18px 20px;
}
.account {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-top: 24px;
  padding: 20px 28px;
}
@media (max-width: 640px) {
  .profile-banner {
    padding: 28px 24px;
  }
  .banner-mark {
    position: absolute;
    right: -20px;
    bottom: -24px;
    width: 116px;
    height: 116px;
    border-radius: 26px;
  }
  .banner-mark svg {
    width: 96px;
    height: 96px;
  }
  .shortcuts {
    grid-template-columns: 1fr;
  }
  .shortcut + .shortcut {
    border-top: 1px solid var(--color-black);
    border-left: 0;
  }
  .account {
    flex-direction: column;
    align-items: stretch;
  }
}
@media (prefers-reduced-motion: reduce) {
  .shortcut-arrow {
    transition: none;
  }
}
</style>
