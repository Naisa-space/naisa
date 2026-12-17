-- 13단계 이사업체 회원. 회원 1명당 업체 신청 1건(manager_id UNIQUE)이고, 승인·영업·서비스 이용 상태를 따로 둔다.
CREATE TABLE moving_company (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    manager_id BIGINT UNSIGNED NOT NULL,
    name VARCHAR(100) NOT NULL,
    business_number CHAR(10) NULL,
    representative_name VARCHAR(50) NULL,
    phone VARCHAR(20) NULL,
    business_address VARCHAR(255) NULL,
    introduction VARCHAR(1000) NULL,
    approval_status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    business_status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    service_status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    rejection_reason VARCHAR(500) NULL,
    service_status_reason VARCHAR(500) NULL,
    submitted_at DATETIME(3) NULL,
    reviewed_at DATETIME(3) NULL,
    reviewed_by BIGINT UNSIGNED NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_moving_company_manager UNIQUE (manager_id),
    CONSTRAINT uk_moving_company_business_number UNIQUE (business_number),
    CONSTRAINT chk_moving_company_approval CHECK (approval_status IN ('DRAFT', 'PENDING', 'APPROVED', 'REJECTED')),
    CONSTRAINT chk_moving_company_business CHECK (business_status IN ('OPEN', 'PAUSED')),
    CONSTRAINT chk_moving_company_service CHECK (service_status IN ('ACTIVE', 'SUSPENDED')),
    CONSTRAINT fk_moving_company_manager FOREIGN KEY (manager_id) REFERENCES app_user (id),
    CONSTRAINT fk_moving_company_reviewer FOREIGN KEY (reviewed_by) REFERENCES app_user (id),
    INDEX idx_moving_company_approval (approval_status, submitted_at, id)
) DEFAULT CHARACTER SET utf8mb4;

-- 사업자등록증 등 증빙. 파일 내용은 비공개 저장소(file_asset)에 있고 신청자 본인과 관리자만 받는다.
CREATE TABLE partner_document (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT UNSIGNED NOT NULL,
    document_type VARCHAR(32) NOT NULL,
    file_asset_id BIGINT UNSIGNED NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    uploaded_by BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(3) NOT NULL,
    deleted_at DATETIME(3) NULL,
    CONSTRAINT uk_partner_document_file UNIQUE (file_asset_id),
    CONSTRAINT chk_partner_document_type CHECK (document_type IN ('BUSINESS_REGISTRATION', 'OTHER')),
    CONSTRAINT fk_partner_document_company FOREIGN KEY (company_id) REFERENCES moving_company (id),
    CONSTRAINT fk_partner_document_file FOREIGN KEY (file_asset_id) REFERENCES file_asset (id),
    CONSTRAINT fk_partner_document_uploader FOREIGN KEY (uploaded_by) REFERENCES app_user (id),
    INDEX idx_partner_document_company (company_id, deleted_at, id)
) DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE moving_company_region (
    company_id BIGINT UNSIGNED NOT NULL,
    region_code VARCHAR(16) NOT NULL,
    PRIMARY KEY (company_id, region_code),
    CONSTRAINT fk_moving_company_region_company FOREIGN KEY (company_id) REFERENCES moving_company (id)
) DEFAULT CHARACTER SET utf8mb4;

CREATE TABLE moving_company_service (
    company_id BIGINT UNSIGNED NOT NULL,
    service_code VARCHAR(32) NOT NULL,
    PRIMARY KEY (company_id, service_code),
    CONSTRAINT fk_moving_company_service_company FOREIGN KEY (company_id) REFERENCES moving_company (id)
) DEFAULT CHARACTER SET utf8mb4;
