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
export const actionTexts: Record<MatchAction, ActionText> = {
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
  REQUEST_CANCEL: {
    label: '취소 요청',
    title: '확정된 매칭 취소 요청',
    description: '확정된 이사의 취소를 요청할까요? 상대가 동의하면 매칭이 취소되고, 거절하면 매칭이 그대로 유지돼요.',
    confirm: '취소 요청하기',
    busy: '요청 중…',
    variant: 'dangerline',
    reason: { label: '취소 사유', required: true },
  },
  ACCEPT_CANCEL: {
    label: '취소 동의',
    title: '매칭 취소 동의',
    description:
      '취소에 동의할까요? 매칭과 견적 요청이 모두 끝나고 되돌릴 수 없어요. 마감된 다른 견적도 다시 열리지 않아, 업체를 다시 찾으려면 새로 견적을 요청해야 해요.',
    confirm: '동의하고 취소하기',
    busy: '처리 중…',
    variant: 'dangerline',
  },
  REJECT_CANCEL: {
    label: '취소 거절',
    title: '취소 요청 거절',
    description: '취소 요청을 거절할까요? 매칭은 확정 상태로 유지되고, 상대가 다시 취소를 요청할 수 있어요.',
    confirm: '거절하고 유지하기',
    busy: '처리 중…',
    variant: 'outline',
    reason: { label: '거절 사유', required: false },
  },
  START: {
    label: '이사 시작',
    title: '이사 시작',
    description: '이사를 시작했다고 고객에게 알릴까요? 시작한 뒤에는 매칭을 취소할 수 없어요.',
    confirm: '시작하기',
    busy: '처리 중…',
    variant: 'primary',
  },
  COMPLETE: {
    label: '이사 완료',
    title: '이사 완료',
    description: '이사를 모두 마쳤나요? 완료로 바꾸면 되돌릴 수 없어요.',
    confirm: '완료하기',
    busy: '처리 중…',
    variant: 'primary',
  },
}
