import { ApiClientError } from '@/shared/api'

import type {
  PartnerApprovalStatus,
  PartnerBusinessStatus,
  PartnerDocumentType,
  PartnerMissing,
  PartnerServiceStatus,
} from '../model/types'

export const approvalStatusLabels: Record<PartnerApprovalStatus, string> = {
  DRAFT: '작성 중',
  PENDING: '승인 대기',
  APPROVED: '승인 완료',
  REJECTED: '반려',
}

export const documentTypeLabels: Record<PartnerDocumentType, string> = {
  BUSINESS_REGISTRATION: '사업자등록증',
  OTHER: '기타 증빙',
}

export const missingLabels: Record<PartnerMissing, string> = {
  BUSINESS_INFO: '사업자 정보',
  BUSINESS_REGISTRATION: '사업자등록증',
}

/** 숫자 10자리를 123-45-67890으로 보여 준다. */
export function formatBusinessNumber(digits: string | null): string {
  if (!digits || !/^\d{10}$/.test(digits)) return digits ?? ''
  return `${digits.slice(0, 3)}-${digits.slice(3, 5)}-${digits.slice(5)}`
}

export function formatFileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

/** 서버 오류를 화면 문구로 바꾼다. 형식 오류는 서버 문구를 그대로 쓴다. */
export function partnerErrorMessage(error: unknown): string {
  if (!(error instanceof ApiClientError)) return '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
  switch (error.code) {
    case 'COMMON_400':
    case 'PARTNER_SUBMIT_400':
    case 'PARTNER_DOC_400':
    case 'PARTNER_DOC_413':
    case 'PARTNER_DOC_409':
    case 'PARTNER_BN_409':
    case 'PARTNER_ROLE_409':
    case 'PARTNER_SUSPENDED':
      return error.message
    case 'PARTNER_409':
      return '심사 중이거나 승인된 신청은 고칠 수 없어요. 상태 화면을 확인해 주세요.'
    case 'NETWORK_TIMEOUT':
    case 'NETWORK_ERROR':
      return '서버와 연결하지 못했어요. 연결 상태를 확인하고 다시 시도해 주세요.'
    default:
      return '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.'
  }
}

/** 서버의 시간대 없는 UTC 시각을 이 기기 시간으로 보여 준다. */
export function formatDateTime(utc: string | null): string {
  if (!utc) return ''
  const date = new Date(/[zZ]|[+-]\d\d:\d\d$/.test(utc) ? utc : `${utc}Z`)
  return Number.isNaN(date.getTime()) ? utc : date.toLocaleString('ko-KR', { dateStyle: 'medium', timeStyle: 'short' })
}

export const businessStatusLabels: Record<PartnerBusinessStatus, string> = {
  OPEN: '영업 중',
  PAUSED: '휴업',
}

export const serviceStatusLabels: Record<PartnerServiceStatus, string> = {
  ACTIVE: '이용 중',
  SUSPENDED: '이용 정지',
}
