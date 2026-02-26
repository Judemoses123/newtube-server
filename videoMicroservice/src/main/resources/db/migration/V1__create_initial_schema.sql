-- V1__create_initial_schema.sql
-- FINAL SINGLE FILE - Complete schema for Video microservice

-- =============================================
-- 1. tags table
-- =============================================
CREATE TABLE IF NOT EXISTS tags (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(64)  NOT NULL,
    usage_count     BIGINT       NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    UNIQUE KEY uk_tag_name (name),
    INDEX idx_tag_name (name)
);

-- =============================================
-- 2. videos table (ALL columns from Video entity)
-- =============================================
CREATE TABLE IF NOT EXISTS videos (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    title                 VARCHAR(255),
    description           TEXT,
    file_name             VARCHAR(255),
    file_size             BIGINT,
    mime_type             VARCHAR(255),
    visibility            VARCHAR(255) NOT NULL,
    video_url             VARCHAR(255),
    thumbnail_url         VARCHAR(255),
    channel_name          VARCHAR(255),
    channel_picture_url   VARCHAR(255),
    uploaded_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    user_id               BIGINT,
    view_count            BIGINT       NOT NULL DEFAULT 0,
    upload_id             VARCHAR(255),
    upload_status         VARCHAR(255) DEFAULT 'INITIATED',
    upload_percentage     INT          DEFAULT 0
);

-- =============================================
-- 3. videoresolutions table
-- =============================================
CREATE TABLE IF NOT EXISTS videoresolutions (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    video_id      BIGINT       NOT NULL,
    resolution    INT          NOT NULL,
    status        ENUM('PENDING', 'PROCESSING', 'DONE', 'FAILED') NOT NULL,
    output_url    VARCHAR(255),
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),

    FOREIGN KEY (video_id) REFERENCES videos(id) ON DELETE CASCADE
);

-- =============================================
-- 4. video_tags join table
-- =============================================
CREATE TABLE IF NOT EXISTS video_tags (
    video_id BIGINT NOT NULL,
    tag_id   BIGINT NOT NULL,

    PRIMARY KEY (video_id, tag_id),

    FOREIGN KEY (video_id) REFERENCES videos(id) ON DELETE CASCADE,
    FOREIGN KEY (tag_id)   REFERENCES tags(id)   ON DELETE CASCADE
);

-- =============================================
-- Indexes (no IF NOT EXISTS - MySQL doesn't support it here)
-- =============================================
CREATE INDEX idx_videos_user_id       ON videos(user_id);
CREATE INDEX idx_videos_upload_status ON videos(upload_status);
CREATE INDEX idx_videoresolutions_video_id ON videoresolutions(video_id);