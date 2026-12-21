import type { Room } from '../model/types'

/** 이름에서 번호를 뗀 공간 종류. 욕실1 → 욕실, 방 2 → 방 */
export const roomTypeOf = (name: string) => name.trim().replace(/\s*\d+$/, '') || name.trim()

/** 이름을 바꿔 종류가 드러나지 않을 때만 원래 종류를 흐리게 보여 준다. */
export function roomTypeHint(room: Pick<Room, 'name' | 'type'>): string | undefined {
  if (!room.type) return undefined
  return roomTypeOf(room.name) === room.type ? undefined : room.type
}
