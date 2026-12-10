/** localStorage에 담기 어려운 이미지와 버전 기록을 두는 IndexedDB. 키는 [워크스페이스 ID, 항목 ID]다. */
const DATABASE = 'naisa'
const STORES = ['floor-plan-images', 'workspace-versions'] as const

function openDatabase(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const request = indexedDB.open(DATABASE, 2)
    request.onupgradeneeded = () => {
      for (const store of STORES)
        if (!request.result.objectStoreNames.contains(store))
          request.result.createObjectStore(store)
    }
    request.onsuccess = () => resolve(request.result)
    request.onerror = () => reject(request.error)
  })
}

export async function runInStore<T>(
  name: (typeof STORES)[number],
  mode: IDBTransactionMode,
  action: (store: IDBObjectStore) => IDBRequest<T>,
): Promise<T> {
  const database = await openDatabase()
  try {
    return await new Promise<T>((resolve, reject) => {
      const transaction = database.transaction(name, mode)
      const request = action(transaction.objectStore(name))
      transaction.oncomplete = () => resolve(request.result)
      transaction.onerror = transaction.onabort = () => reject(transaction.error)
    })
  } finally {
    database.close()
  }
}

/** 워크스페이스 하나에 속한 모든 항목 */
export const workspaceRange = (workspaceId: string) =>
  IDBKeyRange.bound([workspaceId], [workspaceId, []])
