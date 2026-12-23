-- A reference rather than membership; keep the ID after workspace deletion.
ALTER TABLE inquiry ADD COLUMN workspace_id BIGINT UNSIGNED NULL;

CREATE TABLE inquiry_photo (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    inquiry_id BIGINT UNSIGNED NOT NULL,
    object_key VARCHAR(255) NOT NULL UNIQUE,
    CONSTRAINT fk_inquiry_photo_inquiry FOREIGN KEY (inquiry_id) REFERENCES inquiry (id) ON DELETE CASCADE
);
