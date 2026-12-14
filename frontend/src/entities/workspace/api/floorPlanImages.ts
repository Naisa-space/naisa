import { runInStore, workspaceRange } from './database'
import { downloadFloorPlanImage, uploadFloorPlanImage } from './floorPlanImageApi'
import { isSharedId } from './sharedWorkspaceApi'

/**
 * 평면도 원본 이미지. 이 브라우저(IndexedDB)에 두고, 함께 편집하는 워크스페이스는 서버에도 올린다.
 * 이 브라우저에 없으면 서버에서 받아 이 브라우저에 다시 둔다.
 */
const STORE = 'floor-plan-images'

const saveLocal = (workspaceId: string, imageId: string, image: Blob) =>
  runInStore(STORE, 'readwrite', (store) => store.put(image, [workspaceId, imageId]))

const fetchLocal = (workspaceId: string, imageId: string) =>
  runInStore<Blob | undefined>(STORE, 'readonly', (store) => store.get([workspaceId, imageId]))

/** 함께 편집하면 서버에 올려야 성공이다. 이 브라우저에 두는 것은 다음에 빨리 열기 위한 것이라 실패해도 된다. */
export async function saveFloorPlanImage(workspaceId: string, imageId: string, image: Blob) {
  if (!isSharedId(workspaceId)) return saveLocal(workspaceId, imageId, image)
  await uploadFloorPlanImage(workspaceId, imageId, image)
  await saveLocal(workspaceId, imageId, image).catch(() => undefined)
}

export async function fetchFloorPlanImage(
  workspaceId: string,
  imageId: string,
): Promise<Blob | undefined> {
  const local = await fetchLocal(workspaceId, imageId).catch(() => undefined)
  if (local || !isSharedId(workspaceId)) return local
  const image = await downloadFloorPlanImage(workspaceId, imageId)
  if (image) await saveLocal(workspaceId, imageId, image).catch(() => undefined)
  return image
}

/** 서버로 옮길 때도 쓴다. 옮겨 갈 곳이 서버 워크스페이스면 이미지를 서버에 올린다. */
export async function copyFloorPlanImages(from: string, to: string) {
  const keys = await runInStore(STORE, 'readonly', (store) =>
    store.getAllKeys(workspaceRange(from)),
  )
  for (const [, imageId] of keys as [string, string][]) {
    const image = await fetchLocal(from, imageId)
    if (image) await saveFloorPlanImage(to, imageId, image)
  }
}

/**
 * 이 브라우저에 둔 이미지를 서버에 다시 올린다. 버전을 복원하기 전에 쓴다.
 * 서버는 페이지와 서버 버전이 가리키지 않는 이미지를 하루 뒤 지우므로, 그 버전의 이미지가 서버에 없을 수 있다.
 * 서버에 이미 있으면 다시 올려도 바뀌지 않는다. 이 브라우저에도 없는 이미지는 건너뛴다.
 */
export async function reuploadFloorPlanImages(workspaceId: string, imageIds: Iterable<string>) {
  if (!isSharedId(workspaceId)) return
  for (const imageId of new Set(imageIds)) {
    // 읽기 실패는 "없음"과 달리 다시 올리지 못한 것이라 호출한 쪽에 알린다.
    const image = await fetchLocal(workspaceId, imageId)
    if (image) await uploadFloorPlanImage(workspaceId, imageId, image)
  }
}

/** 이 브라우저에 둔 이미지를 모두 지운다. 서버의 이미지는 지우지 않는다. */
export const deleteFloorPlanImages = (workspaceId: string) =>
  runInStore(STORE, 'readwrite', (store) => store.delete(workspaceRange(workspaceId)))
