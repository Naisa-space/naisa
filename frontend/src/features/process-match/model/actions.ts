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
  REJECT: {
    label: '거절',
    title: '매칭 요청 거절',
    description: '이 매칭 요청을 거절할까요? 거절하면 되돌릴 수 없고, 고객이 이 견적을 다시 고를 수 없어요.',
    confirm: '거절하기',
    busy: '거절 중…',
    variant: 'dangerline',
    reason: { label: '거절 사유', required: false },
  },
  ACCEPT: {
    label: '매칭 수락',
    title: '매칭 요청 수락',
    description:
      '고객이 고른 금액과 조건으로 이사를 맡을까요? 수락하면 매칭이 확정되어 이 요청의 다른 견적은 마감되고, 확정 뒤에는 고객이 동의해야 취소할 수 있어요.',
    confirm: '수락하고 확정하기',
    busy: '수락 중…',
    variant: 'primary',
  },
}
