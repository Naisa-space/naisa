/** 계약: docs/07_API_SPEC.md `13단계 이사업체 회원·권한 계약` */
export type PartnerApprovalStatus = 'DRAFT' | 'PENDING' | 'APPROVED' | 'REJECTED'
export type PartnerBusinessStatus = 'OPEN' | 'PAUSED'
export type PartnerServiceStatus = 'ACTIVE' | 'SUSPENDED'
export type PartnerDocumentType = 'BUSINESS_REGISTRATION' | 'OTHER'
/** 제출에 아직 필요한 항목 */
export type PartnerMissing = 'BUSINESS_INFO' | 'BUSINESS_REGISTRATION'

export interface PartnerDocument {
  id: number
  type: PartnerDocumentType
  originalName: string
  mimeType: string
  sizeBytes: number
  createdAt: string
}

/** 신청자 본인이 보는 가입 신청. 역할·승인 상태는 서버만 정한다. */
export interface PartnerApplication {
  id: number
  managerId: number
  name: string
  /** 숫자 10자리 */
  businessNumber: string | null
  representativeName: string | null
  phone: string | null
  businessAddress: string | null
  introduction: string | null
  approvalStatus: PartnerApprovalStatus
  serviceStatus: PartnerServiceStatus
  rejectionReason: string | null
  /** 작성 중·반려면 true. 정보·증빙을 고칠 수 있다. */
  editable: boolean
  /** 반려되어 고쳐 다시 제출할 수 있으면 true */
  resubmittable: boolean
  missing: PartnerMissing[]
  documents: PartnerDocument[]
  /** 제출·승인·반려 이력(오래된 순). 처리한 관리자는 담지 않는다. */
  reviewHistory: { type: 'SUBMITTED' | 'APPROVED' | 'REJECTED'; reason: string | null; createdAt: string }[]
  /** 시간대 표시 없는 UTC */
  submittedAt: string | null
  reviewedAt: string | null
  createdAt: string
  updatedAt: string
}

export interface BusinessInfo {
  name: string
  businessNumber: string
  representativeName: string
  phone: string
  businessAddress: string
  introduction: string | null
}

/** 승인된 업체 회원 본인의 업체. 사업자등록번호는 승인 후 바꿀 수 없다. */
export interface PartnerProfile {
  id: number
  name: string
  businessNumber: string
  representativeName: string
  phone: string
  businessAddress: string
  introduction: string | null
  approvalStatus: PartnerApprovalStatus
  businessStatus: PartnerBusinessStatus
  serviceStatus: PartnerServiceStatus
  serviceStatusReason: string | null
  /** 서비스 이용 정지면 false. 조회만 할 수 있다. */
  editable: boolean
  regions: string[]
  moveTypes: string[]
  serviceOptions: string[]
  updatedAt: string
}

export interface PartnerProfileInput {
  name: string
  representativeName: string
  phone: string
  businessAddress: string
  introduction: string | null
}

export interface PartnerOption {
  code: string
  label: string
}

export interface PartnerOptions {
  regions: PartnerOption[]
  moveTypes: PartnerOption[]
  serviceOptions: PartnerOption[]
}
