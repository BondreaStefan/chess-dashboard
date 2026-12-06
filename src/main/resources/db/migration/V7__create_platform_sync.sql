CREATE TABLE platform_sync (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id     BIGINT      NOT NULL,
    platform       VARCHAR(20) NOT NULL,
    status         VARCHAR(20) NOT NULL,
    started_at     TIMESTAMPTZ,
    last_synced_at TIMESTAMPTZ,
    last_archive   VARCHAR(7),
    etag           VARCHAR(255),
    last_error     TEXT,
    CONSTRAINT fk_platform_sync_student FOREIGN KEY (student_id)
        REFERENCES student (id) ON DELETE CASCADE,
    CONSTRAINT uq_platform_sync_student_platform UNIQUE (student_id, platform)
);