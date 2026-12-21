-- 평면도 이미지에서 방·문·창을 읽는 작업(#122). 원본 이미지는 저장하지 않고, 다시 인코딩한 이미지의 해시와 결과만 남긴다.
-- 같은 해시·프롬프트 버전의 완료된 결과가 있으면 AI를 부르지 않고 재사용한다("다시 인식"은 재사용하지 않는다).
CREATE TABLE floor_plan_scan (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    project_id BIGINT UNSIGNED NOT NULL,
    requested_by BIGINT UNSIGNED NOT NULL,
    image_hash BINARY(32) NOT NULL,
    prompt_version SMALLINT UNSIGNED NOT NULL,
    status VARCHAR(12) NOT NULL,
    layout TEXT NULL,
    error_message VARCHAR(200) NULL,
    cached BOOLEAN NOT NULL DEFAULT FALSE,
    attempts TINYINT UNSIGNED NOT NULL DEFAULT 0,
    input_tokens INT UNSIGNED NULL,
    output_tokens INT UNSIGNED NULL,
    latency_ms INT UNSIGNED NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_floor_plan_scan_project FOREIGN KEY (project_id) REFERENCES move_project (id),
    CONSTRAINT fk_floor_plan_scan_user FOREIGN KEY (requested_by) REFERENCES app_user (id),
    INDEX idx_floor_plan_scan_cache (image_hash, prompt_version, status),
    INDEX idx_floor_plan_scan_quota (requested_by, created_at),
    INDEX idx_floor_plan_scan_stale (status, updated_at)
) DEFAULT CHARACTER SET utf8mb4;
