import type { Room } from '../model/types'

/** 이름에서 번호를 뗀 공간 종류. 욕실1 → 욕실, 방 2 → 방 */
export const roomTypeOf = (name: string) => name.trim().replace(/\s*\d+$/, '') || name.trim()

/** 이름 오른쪽에 흐리게 보여 줄 원래 공간 종류. 평면도가 정한 종류가 없으면 이름에서 번호를 뗀 값이다. */
export const roomTypeHint = (room: Pick<Room, 'name' | 'type'>): string =>
  room.type ?? roomTypeOf(room.name)
