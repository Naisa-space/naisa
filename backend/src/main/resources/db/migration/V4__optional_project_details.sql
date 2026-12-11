ALTER TABLE move_project
    MODIFY COLUMN move_date DATE NULL,
    ADD COLUMN address VARCHAR(255) NULL AFTER move_date;
