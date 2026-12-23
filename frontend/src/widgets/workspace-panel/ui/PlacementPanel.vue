<script setup lang="ts">
import { Camera, ChevronLeft, ImageUp, Pencil, Plus, RotateCw, Trash2 } from '@lucide/vue'
import { UiAlert, UiBadge, UiButton, UiEmptyState, UiModal } from '@naisa/ui'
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
  RenameRoomModal,
  RoomForm,
  type RoomInput,
  useLayoutEditorStore,
  WallpaperPicker,
} from '@/features/edit-layout'
import { PhotoFurnitureDialog } from '@/features/scan-furniture'

import PanelFrame from './PanelFrame.vue'
import PanelSection from './PanelSection.vue'

const emit = defineEmits<{ register: [] }>()
const editor = useLayoutEditorStore()
const roomModal = ref(false)
const editingRoom = ref<Room>()
const statusBadge = { OWNED: 'owned', PLANNED: 'planned', DISPOSAL: 'disposal' } as const
const photoOpen = ref(false)
/** 평면도로 만든 방은 자리를 평면도에서 고치므로 여기서는 이름만 바꾼다. */
const renaming = ref<Room>()
const renameOpen = ref(false)
function openRename(room: Room) {
  renaming.value = room
  renameOpen.value = true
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
const selectedIssueCount = computed(() => selectedIssues.value.length + selectedLiving.value.length)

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
      <!-- 평면도로 시작하는 것이 기본이다. 평면도가 없을 때만 방 치수를 직접 넣는다. -->
      <div class="rounded-card bg-green50 p-5">
        <p class="font-bold text-black">평면도를 넣고 시작해요</p>
        <p class="mt-1 text-gray700-psm">
          평면도 이미지를 올리면 AI가 방·문·창문을 읽어 바로 2D·3D로 만들어요.
        </p>
        <UiButton class="mt-4 w-full" :disabled="editor.readOnly" @click="emit('register')">
          <ImageUp class="size-4" aria-hidden="true" />평면도 올리기
        </UiButton>
      </div>
      <details class="mt-5 rounded-card border border-gray200 p-4">
        <summary class="cursor-pointer text-sm font-semibold text-gray700">
          평면도가 없으면 방 치수 직접 입력하기
        </summary>
        <p class="mt-3 mb-4 text-gray700-psm">
          방 안쪽 치수를 입력해 주세요. 방은 나중에 더 추가할 수 있어요.
        </p>
        <RoomForm @submit="submitRoom" />
      </details>
    </template>

    <template v-else-if="editor.selected">
      <div class="flex items-center gap-4 rounded-input bg-gray100 p-3">
        <img :src="furnitureImage(editor.selected.kind)" alt="" class="size-20 object-contain" />
        <div>
          <UiBadge :variant="statusBadge[editor.selected.status]">
            {{ FURNITURE_STATUS_LABEL[editor.selected.status] }}
          </UiBadge>
          <p class="mt-2 text-gray700-psm">{{ formatSize(editor.selected) }}</p>
          <!-- 끌어 옮기는 동안 겹침이 생기고 풀려도 높이가 그대로인 한 줄 요약. 자세한 내용은 폼 아래에 둔다. -->
          <p
            class="mt-1 text-xs font-semibold"
            :class="selectedIssueCount ? 'text-red600-error' : 'text-gray700'"
            role="status"
          >
            {{
              selectedIssueCount
                ? `확인할 곳 ${selectedIssueCount}개 · 아래에서 확인`
                : '겹치거나 막는 곳 없음'
            }}
          </p>
        </div>
      </div>
      <FurnitureForm
        :key="editor.selected.id"
        class="mt-5"
        :item="editor.selected"
        @change="editor.updateFurniture(editor.selected.id, $event)"
      />
      <!-- 폼 아래에 두어, 경고가 생기거나 사라져도 입력 칸이 밀리지 않게 한다. -->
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
    </template>

    <template v-else>
      <!-- 방이 많으면(평면도 인식 등) 처음에는 접어 두어 아래 구역이 바로 보이게 한다. -->
      <PanelSection title="방" :count="editor.rooms.length" :default-open="editor.rooms.length <= 6">
        <!-- 이미지로 등록한 방은 그린 자리를 유지해야 하므로 평면도 위에서 고친다. -->
        <div v-if="editor.page?.floorPlan" class="flex flex-col gap-3">
          <ul class="flex flex-wrap gap-1.5" aria-label="방 이름 바꾸기">
            <li v-for="room in editor.rooms" :key="room.id">
              <button
                type="button"
                class="room-chip"
                :aria-label="`${room.name} 이름 바꾸기`"
                @click="openRename(room)"
              >
                {{ room.name }}
                <span v-if="roomTypeHint(room)" class="text-xs font-normal text-gray500">
                  {{ roomTypeHint(room) }}
                </span>
                <Pencil class="size-3 text-gray500" aria-hidden="true" />
              </button>
            </li>
          </ul>
          <UiButton size="sm" variant="outline" class="self-start" @click="emit('register')">
            평면도 수정
          </UiButton>
        </div>
        <ul v-else class="flex flex-wrap gap-1.5">
          <li v-for="room in editor.rooms" :key="room.id">
            <button
              type="button"
              class="room-chip"
              :aria-label="`${room.name} 수정`"
              @click="openRoom(room)"
            >
              {{ room.name }}<Pencil class="size-3 text-gray500" aria-hidden="true" />
            </button>
          </li>
          <li>
            <button type="button" class="room-chip room-chip-add" @click="openRoom()">
              <Plus class="size-3.5" aria-hidden="true" />방 추가
            </button>
          </li>
        </ul>
      </PanelSection>

      <PanelSection title="생활 동선 · 콘센트">
        <LivingSection
          v-model:show-paths="editor.showLiving"
          :rooms="editor.rooms"
          :report="editor.living"
          :read-only="editor.readOnly"
          @outlets="editor.setOutlets"
        />
      </PanelSection>

      <PanelSection title="벽지">
        <WallpaperPicker
          v-if="editor.page"
          :model-value="editor.page.wallpaper"
          @update:model-value="editor.setWallpaper"
        />
      </PanelSection>

      <PanelSection title="가구 추가">
        <template #action>
          <UiButton
            size="sm"
            variant="outline"
            :disabled="!photoProjectId || editor.readOnly"
            :title="photoProjectId ? undefined : '함께 작업으로 옮긴 워크스페이스에서 쓸 수 있어요'"
            @click="photoOpen = true"
          >
            <Camera class="size-4" aria-hidden="true" />사진으로 추가
          </UiButton>
        </template>
        <FurnitureCatalog @add="editor.addFurniture" />
        <PhotoFurnitureDialog
          v-if="photoProjectId"
          v-model:open="photoOpen"
          :project-id="photoProjectId"
          @add="editor.addFurniture"
        />
      </PanelSection>

      <PanelSection title="배치한 가구" :count="editor.furniture.length">
        <UiEmptyState
          v-if="!editor.furniture.length"
          :image="characterMeasure"
          :image-height="100"
          title="아직 배치한 가구가 없어요"
          description="위에서 가구를 고르면 방 가운데에 놓여요."
        />
        <ul v-else class="-mx-2">
          <li v-for="item in editor.furniture" :key="item.id">
            <button
              type="button"
              class="flex w-full items-center gap-2 rounded-input p-2 text-left -outline-offset-2 hover:bg-gray100"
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
      </PanelSection>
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

  <RenameRoomModal v-model:open="renameOpen" :room="renaming" />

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

<style scoped>
/* 방 칩: 작게 여러 개가 한눈에 들어오게 한다. */
.room-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border-radius: 999px;
  border: 1px solid var(--color-gray200);
  background: var(--color-gray100);
  padding: 5px 10px;
  font-size: 13px;
  font-weight: 700;
  color: var(--color-black);
  transition: border-color 0.15s ease, background 0.15s ease;
}
.room-chip:hover {
  border-color: var(--color-evergreen);
  background: var(--color-green50);
}
.room-chip-add {
  border-style: dashed;
  border-color: var(--color-gray300);
  background: var(--color-white);
  color: var(--color-evergreen);
}
</style>
