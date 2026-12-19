import type { MatchAction } from '@/entities/moving-match'
import type { ButtonVariant } from '@naisa/ui'

export interface ActionText {
  label: string
  title: string
  description: string
  confirm: string
  busy: string
  variant: ButtonVariant
  /** 사유 입력. 없으면 받지 않는다. */
  reason?: { label: string; required: boolean }
}

/** 동작마다의 확인 문구. 어떤 동작을 할 수 있는지는 서버가 준 actions가 정한다. */
export const actionTexts: Partial<Record<MatchAction, ActionText>> = {
  CANCEL_SELECTION: {
    label: '선택 취소',
    title: '업체 선택 취소',
    description: '이 업체 선택을 취소할까요? 취소하면 받은 견적에서 바로 다른 업체를 고를 수 있어요.',
    confirm: '선택 취소하기',
    busy: '취소 중…',
    variant: 'dangerline',
  },
}
