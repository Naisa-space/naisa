-- 업로드한 파일. 내용은 파일 저장소(storage_type)에 있고 여기에는 위치와 검증 정보만 둔다.
CREATE TABLE file_asset (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    storage_type VARCHAR(10) NOT NULL,
    object_key VARCHAR(500) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT UNSIGNED NOT NULL,
    file_hash BINARY(32) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uk_file_asset_storage_key UNIQUE (storage_type, object_key)
) DEFAULT CHARACTER SET utf8mb4;

-- 페이지의 평면도(floorPlan.imageId)가 가리키는 이미지. 이미지 ID는 화면이 만든 UUID다.
-- 버전 기록이 예전 이미지를 가리킬 수 있어 페이지에서 평면도를 바꿔도 지우지 않는다.
CREATE TABLE floor_plan_image (
    project_id BIGINT UNSIGNED NOT NULL,
    image_id CHAR(36) NOT NULL,
    file_asset_id BIGINT UNSIGNED NOT NULL,
    width INT UNSIGNED NOT NULL,
    height INT UNSIGNED NOT NULL,
    uploaded_by BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(3) NOT NULL,
    PRIMARY KEY (project_id, image_id),
    CONSTRAINT uk_floor_plan_image_file UNIQUE (file_asset_id),
    CONSTRAINT fk_floor_plan_image_project FOREIGN KEY (project_id) REFERENCES move_project (id),
    CONSTRAINT fk_floor_plan_image_file FOREIGN KEY (file_asset_id) REFERENCES file_asset (id),
    CONSTRAINT fk_floor_plan_image_uploader FOREIGN KEY (uploaded_by) REFERENCES app_user (id)
) DEFAULT CHARACTER SET utf8mb4;
