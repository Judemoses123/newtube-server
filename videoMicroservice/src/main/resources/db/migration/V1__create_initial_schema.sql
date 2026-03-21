-- V1__initial_schema.sql
-- FINAL CONSOLIDATED SCHEMA

-- 1. Create Tags Table
CREATE TABLE IF NOT EXISTS tags (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(64)  NOT NULL,
    usage_count     BIGINT       NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_tag_name UNIQUE (name)
) ENGINE=InnoDB;

-- 2. Create Videos Table (Consolidated with video_duration)
CREATE TABLE IF NOT EXISTS videos (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    title                 VARCHAR(255) NOT NULL,
    description           TEXT,
    file_name             VARCHAR(255),
    file_size             BIGINT,
    mime_type             VARCHAR(255),
    visibility            VARCHAR(20)  NOT NULL DEFAULT 'PRIVATE',
    video_url             VARCHAR(512),
    thumbnail_url         VARCHAR(512),
    video_duration        DOUBLE       NULL,
    channel_name          VARCHAR(255),
    channel_picture_url   VARCHAR(512),
    user_id               BIGINT       NOT NULL,
    view_count            BIGINT       NOT NULL DEFAULT 0,
    upload_id             VARCHAR(255),
    upload_status         VARCHAR(50)  DEFAULT 'INITIATED',
    upload_percentage     INT          DEFAULT 0,
    uploaded_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),

    INDEX idx_videos_user_id (user_id),
    INDEX idx_videos_upload_status (upload_status)
) ENGINE=InnoDB;

-- 3. Create Video Resolutions Table
CREATE TABLE IF NOT EXISTS video_resolutions (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    video_id      BIGINT       NOT NULL,
    resolution    INT          NOT NULL,
    status        ENUM('PENDING', 'PROCESSING', 'DONE', 'FAILED') NOT NULL DEFAULT 'PENDING',
    output_url    VARCHAR(512),
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),

    CONSTRAINT fk_resolution_video FOREIGN KEY (video_id)
        REFERENCES videos(id) ON DELETE CASCADE,
    INDEX idx_video_resolutions_video_id (video_id)
) ENGINE=InnoDB;

-- 4. Create Video Tags Join Table
CREATE TABLE IF NOT EXISTS video_tags (
    video_id BIGINT NOT NULL,
    tag_id   BIGINT NOT NULL,

    PRIMARY KEY (video_id, tag_id),
    CONSTRAINT fk_vt_video FOREIGN KEY (video_id) REFERENCES videos(id) ON DELETE CASCADE,
    CONSTRAINT fk_vt_tag   FOREIGN KEY (tag_id)   REFERENCES tags(id)   ON DELETE CASCADE
) ENGINE=InnoDB;