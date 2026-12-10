/**
 * 평면도 원본 이미지. 파일 업로드 API 계약이 정해지기 전까지 이 브라우저(IndexedDB)에 둔다.
 * localStorage는 용량이 작아 이미지를 담을 수 없다.
 */
const DATABASE = 'naisa'
const STORE = 'floor-plan-images'

function openDatabase(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const request = indexedDB.open(DATABASE, 1)
    request.onupgradeneeded = () => request.result.createObjectStore(STORE)
    request.onsuccess = () => resolve(request.result)
    request.onerror = () => reject(request.error)
  })
}

async function run<T>(
  mode: IDBTransactionMode,
  action: (store: IDBObjectStore) => IDBRequest<T>,
): Promise<T> {
  const database = await openDatabase()
  try {
    return await new Promise<T>((resolve, reject) => {
      const transaction = database.transaction(STORE, mode)
      const request = action(transaction.objectStore(STORE))
      transaction.oncomplete = () => resolve(request.result)
      transaction.onerror = transaction.onabort = () => reject(transaction.error)
    })
  } finally {
    database.close()
  }
}

export const saveFloorPlanImage = (workspaceId: string, imageId: string, image: Blob) =>
  run('readwrite', (store) => store.put(image, [workspaceId, imageId]))

export const fetchFloorPlanImage = (workspaceId: string, imageId: string) =>
  run<Blob | undefined>('readonly', (store) => store.get([workspaceId, imageId]))

/** 워크스페이스에 등록했던 이미지를 모두 지운다. */
export const deleteFloorPlanImages = (workspaceId: string) =>
  run('readwrite', (store) => store.delete(IDBKeyRange.bound([workspaceId], [workspaceId, []])))
