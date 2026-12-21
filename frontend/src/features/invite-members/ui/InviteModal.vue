<script setup lang="ts">
import { Copy, Check } from '@lucide/vue'
import { UiAlert, UiButton, UiModal, UiSegmentedControl, UiSelect } from '@naisa/ui'
import { computed, ref, useId, watch } from 'vue'

import {
  changeMemberRole,
  deleteInviteLink,
  fetchInviteLink,
  fetchMembers,
  type InviteLink,
  inviteUrl,
  type MemberRole,
  ParticipantAvatar,
  removeMember,
  renewInviteCode,
  ROLE_LABEL,
  saveInviteLink,
  type SharedWorkspace,
  type WorkspaceMember,
} from '@/entities/workspace'
import { ApiClientError } from '@/shared/api'
import { confirmAction } from '@/shared/ui'

import PasswordModal from './PasswordModal.vue'

/** 협업자 초대 링크와 참여자 권한. 링크와 권한은 소유자만 바꾸고, 참여자는 목록을 보고 스스로 나갈 수 있다. */
const { workspace, userId } = defineProps<{ workspace: SharedWorkspace; userId: number }>()
const emit = defineEmits<{ left: [] }>()
const open = defineModel<boolean>('open', { required: true })

type Access = 'open' | 'password'
const ACCESS_OPTIONS = [
  { value: 'open', label: '링크만 있으면 참여' },
  { value: 'password', label: '링크 + 비밀번호' },
] as const
const ROLE_OPTIONS: MemberRole[] = ['EDITOR', 'VIEWER']

const id = useId()
const isOwner = computed(() => workspace.role === 'OWNER')
const members = ref<WorkspaceMember[]>()
/** undefined는 아직 모름, null은 링크가 없음 */
const link = ref<InviteLink | null>()
/** 링크를 만들기 전에 고른 설정 */
const draft = ref<{ access: Access; role: MemberRole }>({ access: 'open', role: 'EDITOR' })
const busy = ref(false)
const error = ref('')
const copied = ref(false)
const asking = ref<'create' | 'switch' | 'change'>()

const access = computed<Access>({
  get: () =>
    link.value ? (link.value.passwordRequired ? 'password' : 'open') : draft.value.access,
  set: (next) => {
    if (!link.value) {
      draft.value.access = next
    } else if (next === 'password' && !link.value.passwordRequired) {
      asking.value = 'switch'
    } else if (next === 'open' && link.value.passwordRequired) {
      void run(() =>
        saveInviteLink(workspace.id, { role: link.value!.role, passwordRequired: false }),
      )
    }
  },
})
const linkRole = computed<MemberRole>({
  get: () => link.value?.role ?? draft.value.role,
  set: (role) => {
    if (!link.value) {
      draft.value.role = role
      return
    }
    const { passwordRequired } = link.value
    void run(() => saveInviteLink(workspace.id, { role, passwordRequired }))
  },
})
const url = computed(() => (link.value ? inviteUrl(link.value.code) : ''))

/** 창을 닫거나 다른 워크스페이스로 바뀌면 바뀐다. 늦게 온 응답을 버린다. */
let visit = 0
watch(
  () => [open.value, workspace.id] as const,
  ([opened]) => {
    visit++
    error.value = ''
    copied.value = false
    if (!opened) return
    members.value = undefined
    link.value = isOwner.value ? undefined : null
    void load(visit)
  },
  { immediate: true },
)

async function load(current: number) {
  try {
    const [list, found] = await Promise.all([
      fetchMembers(workspace.id),
      isOwner.value ? fetchInviteLink(workspace.id) : Promise.resolve(null),
    ])
    if (current !== visit) return
    members.value = list
    link.value = found
  } catch (caught) {
    if (current === visit) error.value = messageOf(caught, '참여자를 불러오지 못했어요.')
  }
}

/** 링크 설정을 바꾸는 요청을 하나씩 보낸다. */
async function run(request: () => Promise<InviteLink | null>) {
  if (busy.value) return
  const current = visit
  busy.value = true
  error.value = ''
  try {
    const next = await request()
    if (current === visit) link.value = next
  } catch (caught) {
    if (current === visit) error.value = messageOf(caught, '초대 링크를 바꾸지 못했어요.')
  } finally {
    busy.value = false
  }
}

function create() {
  if (draft.value.access === 'password') {
    asking.value = 'create'
    return
  }
  void run(() => saveInviteLink(workspace.id, { role: draft.value.role, passwordRequired: false }))
}

function setPassword(password: string) {
  const role = linkRole.value
  asking.value = undefined
  void run(() => saveInviteLink(workspace.id, { role, passwordRequired: true, password }))
}

async function renew() {
  const confirmed = await confirmAction({
    title: '새 링크로 바꿀까요?',
    message: '새 링크로 바꾸면 지금 링크로는 더 이상 들어올 수 없어요.',
    confirmLabel: '바꾸기',
  })
  if (!confirmed) return
  void run(() => renewInviteCode(workspace.id))
}

async function turnOff() {
  const confirmed = await confirmAction({
    title: '링크를 끌까요?',
    message: '링크를 끄면 아직 참여하지 않은 사람은 들어올 수 없어요.',
    confirmLabel: '끄기',
    danger: true,
  })
  if (!confirmed) return
  void run(async () => {
    await deleteInviteLink(workspace.id)
    return null
  })
}

async function copy() {
  try {
    await navigator.clipboard.writeText(url.value)
    copied.value = true
    window.setTimeout(() => (copied.value = false), 2000)
  } catch {
    error.value = '복사하지 못했어요. 링크를 직접 선택해 복사해 주세요.'
  }
}

/** 선택 상자는 member.role을 그대로 보여 주므로, 실패하거나 내보내기를 취소하면 저절로 원래 권한으로 돌아간다. */
async function changeMember(member: WorkspaceMember, value: MemberRole | 'REMOVE') {
  if (value === 'REMOVE') {
    await remove(member)
    return
  }
  await updateMembers(() => changeMemberRole(workspace.id, member.userId, value))
}

async function remove(member: WorkspaceMember) {
  const self = member.userId === userId
  const confirmed = await confirmAction({
    title: self ? '이 워크스페이스에서 나갈까요?' : `${member.displayName} 님을 내보낼까요?`,
    message: '다시 들어오려면 초대 링크가 필요해요.',
    confirmLabel: self ? '나가기' : '내보내기',
    danger: true,
  })
  if (!confirmed) return
  await updateMembers(async () => {
    await removeMember(workspace.id, member.userId)
    if (self) {
      open.value = false
      emit('left')
      return undefined
    }
    return members.value?.filter((item) => item.userId !== member.userId)
  })
}

async function updateMembers(
  request: () => Promise<WorkspaceMember[] | undefined>,
  undo?: () => void,
) {
  if (busy.value) return undo?.()
  const current = visit
  busy.value = true
  error.value = ''
  try {
    const next = await request()
    if (current === visit && next) members.value = next
  } catch (caught) {
    undo?.()
    if (current === visit) error.value = messageOf(caught, '참여자 권한을 바꾸지 못했어요.')
  } finally {
    busy.value = false
  }
}

function messageOf(caught: unknown, fallback: string) {
  return caught instanceof ApiClientError && caught.status !== undefined && caught.status < 500
    ? caught.message
    : fallback
}
</script>

<template>
  <UiModal v-model:open="open" title="함께 작업할 사람 초대">
    <section v-if="isOwner" :aria-labelledby="`${id}-link`">
      <h3 :id="`${id}-link`" class="text-black-h4">초대 링크</h3>
      <p class="mt-1 text-gray700-psm">
        링크를 받은 사람이 로그인하면 이 워크스페이스에 참여해요. 비밀번호를 걸면 4자리 비밀번호를
        입력해야 들어올 수 있어요.
      </p>
      <p v-if="link === undefined && !error" role="status" class="mt-3 text-gray700-psm">
        불러오는 중…
      </p>
      <div v-else class="mt-3 flex flex-col gap-3">
        <UiSegmentedControl v-model="access" label="참여 방식" :options="ACCESS_OPTIONS" />
        <div class="flex items-center gap-2">
          <label :for="`${id}-role`" class="text-gray700-label whitespace-nowrap"> 참여하면 </label>
          <UiSelect
            :id="`${id}-role`"
            v-model="linkRole"
            :disabled="busy"
            class="w-auto"
            :options="ROLE_OPTIONS.map((role) => ({ value: role, label: ROLE_LABEL[role] }))"
          />
        </div>
        <template v-if="link">
          <div class="flex gap-2">
            <input
              :value="url"
              readonly
              aria-label="초대 링크"
              class="input-white-base min-w-0 flex-1"
              @focus="($event.target as HTMLInputElement).select()"
            />
            <UiButton size="md" :disabled="busy" @click="copy">
              <component :is="copied ? Check : Copy" class="size-4" aria-hidden="true" />
              {{ copied ? '복사했어요' : '복사' }}
            </UiButton>
          </div>
          <div class="flex flex-wrap gap-2">
            <UiButton
              v-if="link.passwordRequired"
              size="sm"
              variant="ghost"
              :disabled="busy"
              @click="asking = 'change'"
            >
              비밀번호 바꾸기
            </UiButton>
            <UiButton size="sm" variant="ghost" :disabled="busy" @click="renew">
              새 링크로 바꾸기
            </UiButton>
            <UiButton size="sm" variant="dangerline" :disabled="busy" @click="turnOff">
              링크 끄기
            </UiButton>
          </div>
        </template>
        <UiButton v-else class="self-start" :loading="busy" @click="create">
          초대 링크 만들기
        </UiButton>
      </div>
    </section>

    <section :aria-labelledby="`${id}-members`" :class="isOwner && 'mt-6'">
      <h3 :id="`${id}-members`" class="text-black-h4">
        {{ members ? `참여자 ${members.length}명` : '참여자' }}
      </h3>
      <p v-if="!members && !error" role="status" class="mt-3 text-gray700-psm">불러오는 중…</p>
      <ul v-else-if="members" class="mt-3 flex flex-col gap-2">
        <li v-for="member in members" :key="member.userId" class="flex items-center gap-3">
          <ParticipantAvatar :participant="member" />
          <span class="min-w-0 flex-1 truncate text-sm font-medium text-black">
            {{ member.displayName }}
            <span v-if="member.userId === userId" class="text-gray500">(나)</span>
          </span>
          <UiSelect
            v-if="isOwner && member.role !== 'OWNER'"
            :model-value="member.role"
            :disabled="busy"
            :aria-label="`${member.displayName} 님의 권한`"
            class="w-auto"
            :options="[
              ...ROLE_OPTIONS.map((role) => ({ value: role, label: ROLE_LABEL[role] })),
              { value: 'REMOVE', label: '내보내기' },
            ]"
            @update:model-value="(value) => changeMember(member, value)"
          />
          <UiButton
            v-else-if="member.userId === userId && member.role !== 'OWNER'"
            size="sm"
            variant="dangerline"
            :disabled="busy"
            @click="remove(member)"
          >
            나가기
          </UiButton>
          <span v-else class="text-sm text-gray700">{{ ROLE_LABEL[member.role] }}</span>
        </li>
      </ul>
    </section>

    <UiAlert v-if="error" variant="danger" class="mt-4" role="alert">{{ error }}</UiAlert>

    <template #actions>
      <UiButton variant="ghost" @click="open = false">닫기</UiButton>
    </template>
  </UiModal>

  <PasswordModal
    :open="asking !== undefined"
    :title="
      asking === 'change' ? '새 비밀번호 4자리를 정해 주세요' : '비밀번호 4자리를 정해 주세요'
    "
    @update:open="(opened) => opened || (asking = undefined)"
    @confirm="setPassword"
  />
</template>
