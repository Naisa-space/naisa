import { runInStore, workspaceRange } from './database'

/** 평면도 원본 이미지. 파일 업로드 API 계약이 정해지기 전까지 이 브라우저에 둔다. */
const STORE = 'floor-plan-images'

export const saveFloorPlanImage = (workspaceId: string, imageId: string, image: Blob) =>
  runInStore(STORE, 'readwrite', (store) => store.put(image, [workspaceId, imageId]))

export const fetchFloorPlanImage = (workspaceId: string, imageId: string) =>
  runInStore<Blob | undefined>(STORE, 'readonly', (store) => store.get([workspaceId, imageId]))

export async function copyFloorPlanImages(from: string, to: string) {
  const keys = await runInStore(STORE, 'readonly', (store) =>
    store.getAllKeys(workspaceRange(from)),
  )
  for (const [, imageId] of keys as [string, string][]) {
    const image = await fetchFloorPlanImage(from, imageId)
    if (image) await saveFloorPlanImage(to, imageId, image)
  }
}

/** 워크스페이스에 등록했던 이미지를 모두 지운다. */
export const deleteFloorPlanImages = (workspaceId: string) =>
  runInStore(STORE, 'readwrite', (store) => store.delete(workspaceRange(workspaceId)))
