import { ApiClientError } from '@/shared/api'

/** 목록을 다시 받아야 화면이 서버 상태와 맞는 오류. 권한이 바뀌었거나 품목이 이미 없다. */
export const isStaleInventoryError = (error: unknown) =>
  error instanceof ApiClientError
  && ['PROJECT_403', 'PROJECT_404', 'MOVING_ITEM_404'].includes(error.code)

export function movingErrorMessage(error: unknown): string {
  if (!(error instanceof ApiClientError)) return '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
  switch (error.code) {
    case 'PROJECT_403':
      return '편집 권한이 없어 바꿀 수 없어요. 목록을 새로 불러왔어요.'
    case 'MOVING_ITEM_404':
      return '이미 삭제되었거나 다른 프로젝트의 품목이에요. 목록을 새로 불러왔어요.'
    case 'MOVING_ROOM_404':
      return '선택한 방이 워크스페이스에 없어요. 방을 다시 골라 주세요.'
    case 'COMMON_400':
      return error.message
    default:
      return '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
  }
}
