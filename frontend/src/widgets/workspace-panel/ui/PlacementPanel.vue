<script setup lang="ts">
import { Camera, ChevronLeft, Pencil, RotateCw, Trash2 } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiModal, UiTextField } from '@naisa/ui'
import characterMeasure from '@naisa/ui/assets/character-measure.webp'
import { computed, ref } from 'vue'

import {
  formatNumber,
  formatSize,
  FURNITURE_STATUS_LABEL,
  furnitureImage,
  type Room,
  roomTypeHint,
} from '@/entities/workspace'
import {
  FurnitureCatalog,
  FurnitureForm,
  LivingSection,
  RoomForm,
  type RoomInput,
  useLayoutEditorStore,
  WallpaperPicker,
} from '@/features/edit-layout'
import { PhotoFurnitureDialog } from '@/features/scan-furniture'

import PanelFrame from './PanelFrame.vue'

const emit = defineEmits<{ register: [] }>()
const editor = useLayoutEditorStore()
const roomModal = ref(false)
const editingRoom = ref<Room>()
const statusBadge = { OWNED: 'owned', PLANNED: 'planned', DISPOSAL: 'disposal' } as const
const photoOpen = ref(false)
/** 평면도로 만든 방은 자리를 평면도에서 고치므로 여기서는 이름만 바꾼다. */
const renaming = ref<Room>()
const renameOpen = ref(false)
const newName = ref('')
const renameError = ref('')
function openRename(room: Room) {
  renaming.value = room
  newName.value = room.name
  renameError.value = ''
  renameOpen.value = true
}
function submitRename() {
  const name = newName.value.trim()
  if (!name) {
    renameError.value = '방 이름을 입력해 주세요'
    return
  }
  if (renaming.value) editor.renameRoom(renaming.value.id, name)
  renameOpen.value = false
}
/** 사진 분석은 서버에서 하므로 서버로 옮긴(함께 작업) 워크스페이스에서만 쓴다. */
const photoProjectId = computed(() => editor.shared?.workspaceId)

const title = computed(() => {
  if (!editor.rooms.length) return '평면도 등록'
  const item = editor.selected
  return item ? `${formatNumber(item.number)} · ${item.name}` : '가구 배치'
})
const selectedIssues = computed(() => editor.issues.get(editor.selectedId ?? '') ?? [])
const selectedLiving = computed(() => editor.living.furniture.get(editor.selectedId ?? '') ?? [])

function openRoom(room?: Room) {
  editingRoom.value = room
  roomModal.value = true
}
function submitRoom(input: RoomInput) {
  editor.saveRoom(input, editingRoom.value?.id)
  roomModal.value = false
}
function removeRoom() {
  if (editingRoom.value) editor.removeRoom(editingRoom.value.id)
  editingRoom.value = undefined
  roomModal.value = false
}
</script>

<template>
  <PanelFrame :title="title">
    <template v-if="editor.selected" #header>
      <UiButton size="sm" variant="ghost" @click="editor.select(undefined)">
        <ChevronLeft class="size-4" aria-hidden="true" />목록
      </UiButton>
    </template>

    <template v-if="!editor.rooms.length">
      <p class="mb-4 text-gray700-psm">
        방 안쪽 치수를 입력해 주세요. 방은 나중에 더 추가할 수 있어요.
      </p>
      <RoomForm @submit="submitRoom" />
    </template>

    <template v-else-if="editor.selected">
      <div class="flex items-center gap-4 rounded-input bg-gray100 p-3">
        <img :src="furnitureImage(editor.selected.kind)" alt="" class="size-20 object-contain" />
        <div>
          <UiBadge :variant="statusBadge[editor.selected.status]">
            {{ FURNITURE_STATUS_LABEL[editor.selected.status] }}
          </UiBadge>
          <p class="mt-2 text-gray700-psm">{{ formatSize(editor.selected) }}</p>
        </div>
      </div>
      <UiAlert
        v-for="issue in selectedIssues"
        :key="issue.message"
        class="mt-3"
        :variant="issue.type === 'door' ? 'warning' : 'danger'"
      >
        {{ issue.message }}. 가구를 옮기거나 돌려 보세요.
      </UiAlert>
      <UiAlert v-for="issue in selectedLiving" :key="issue.message" class="mt-3" variant="warning">
        {{ issue.message }}
      </UiAlert>
      <FurnitureForm
        :key="editor.selected.id"
        class="mt-5"
        :item="editor.selected"
        @change="editor.updateFurniture(editor.selected.id, $event)"
      />
    </template>

    <template v-else>
      <h3 class="text-black-h4">방</h3>
      <!-- 이미지로 등록한 방은 그린 자리를 유지해야 하므로 평면도 위에서 고친다. -->
      <div v-if="editor.page?.floorPlan" class="mt-2 flex flex-col gap-2">
        <ul class="flex flex-wrap gap-2" aria-label="방 이름 바꾸기">
          <li v-for="room in editor.rooms" :key="room.id">
            <UiButton
              size="sm"
              variant="secondary"
              :aria-label="`${room.name} 이름 바꾸기`"
              @click="openRename(room)"
            >
              {{ room.name }}
              <span v-if="roomTypeHint(room)" class="text-xs font-normal text-gray500">
                {{ roomTypeHint(room) }}
              </span>
              <Pencil class="size-3" aria-hidden="true" />
            </UiButton>
          </li>
        </ul>
        <UiButton size="sm" variant="outline" class="self-start" @click="emit('register')">
          평면도 수정
        </UiButton>
      </div>
      <ul v-else class="mt-2 flex flex-wrap gap-2">
        <li v-for="room in editor.rooms" :key="room.id">
          <UiButton
            size="sm"
            variant="secondary"
            :aria-label="`${room.name} 수정`"
            @click="openRoom(room)"
          >
            {{ room.name }}<Pencil class="size-3" aria-hidden="true" />
          </UiButton>
        </li>
        <li><UiButton size="sm" variant="outline" @click="openRoom()">방 추가</UiButton></li>
      </ul>

      <LivingSection
        v-model:show-paths="editor.showLiving"
        class="mt-6"
        :rooms="editor.rooms"
        :report="editor.living"
        :read-only="editor.readOnly"
        @outlets="editor.setOutlets"
      />

      <h3 class="mt-6 text-black-h4">벽지</h3>
      <WallpaperPicker
        v-if="editor.page"
        class="mt-2"
        :model-value="editor.page.wallpaper"
        @update:model-value="editor.setWallpaper"
      />

      <div class="mt-6 flex items-center justify-between gap-2">
        <h3 class="text-black-h4">가구 추가</h3>
        <UiButton
          size="sm"
          variant="outline"
          :disabled="!photoProjectId || editor.readOnly"
          :title="photoProjectId ? undefined : '함께 작업으로 옮긴 워크스페이스에서 쓸 수 있어요'"
          @click="photoOpen = true"
        >
          <Camera class="size-4" aria-hidden="true" />사진으로 추가
        </UiButton>
      </div>
      <FurnitureCatalog class="mt-2" @add="editor.addFurniture" />
      <PhotoFurnitureDialog
        v-if="photoProjectId"
        v-model:open="photoOpen"
        :project-id="photoProjectId"
        @add="editor.addFurniture"
      />

      <h3 class="mt-6 text-black-h4">배치한 가구 {{ editor.furniture.length }}</h3>
      <UiEmptyState
        v-if="!editor.furniture.length"
        class="mt-4"
        :image="characterMeasure"
        :image-height="100"
        title="아직 배치한 가구가 없어요"
        description="위에서 가구를 고르면 방 가운데에 놓여요."
      />
      <ul v-else class="-mx-2 mt-2">
        <li v-for="item in editor.furniture" :key="item.id">
          <button
            type="button"
            class="flex w-full items-center gap-2 rounded-input p-2 text-left -outline-offset-2"
            @click="editor.select(item.id)"
          >
            <span class="w-5 text-xs font-bold text-evergreen tabular-nums">
              {{ formatNumber(item.number) }}
            </span>
            <img :src="furnitureImage(item.kind)" alt="" class="size-12 object-contain" />
            <span class="min-w-0 flex-1">
              <span class="block truncate text-sm font-semibold">{{ item.name }}</span>
              <span class="block text-gray500-small">{{ formatSize(item) }}</span>
            </span>
            <UiBadge v-if="editor.issues.has(item.id)" variant="danger">확인 필요</UiBadge>
            <UiBadge v-else :variant="statusBadge[item.status]">
              {{ FURNITURE_STATUS_LABEL[item.status] }}
            </UiBadge>
          </button>
        </li>
      </ul>
    </template>

    <template v-if="editor.selected" #footer>
      <div class="flex gap-2">
        <UiButton class="flex-1" variant="secondary" @click="editor.rotateSelected">
          <RotateCw class="size-4" aria-hidden="true" />90° 돌리기
        </UiButton>
        <UiButton variant="dangerline" @click="editor.removeSelected">
          <Trash2 class="size-4" aria-hidden="true" />빼기
        </UiButton>
      </div>
    </template>
  </PanelFrame>

  <UiModal v-model:open="renameOpen" title="방 이름 바꾸기">
    <form class="flex flex-col gap-4" novalidate @submit.prevent="submitRename">
      <UiTextField
        v-model="newName"
        label="방 이름"
        maxlength="20"
        :error="renameError"
        hint="예: 안방, 아이 방, 서재"
      />
      <div class="flex justify-end gap-2">
        <UiButton variant="ghost" @click="renameOpen = false">취소</UiButton>
        <UiButton type="submit">바꾸기</UiButton>
      </div>
    </form>
  </UiModal>

  <UiModal v-model:open="roomModal" :title="editingRoom ? '방 수정' : '방 추가'">
    <p v-if="editingRoom" class="mb-4 text-gray700-psm">
      방을 삭제하면 안에 둔 가구도 함께 빠져요.
    </p>
    <RoomForm
      v-if="roomModal"
      :key="editingRoom?.id"
      :room="editingRoom"
      @submit="submitRoom"
      @remove="removeRoom"
    />
  </UiModal>
</template>
