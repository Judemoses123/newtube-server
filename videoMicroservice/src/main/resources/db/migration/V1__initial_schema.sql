CREATE TABLE videos (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255),
    description TEXT,
    file_name VARCHAR(255),
    file_size BIGINT,
    mime_type VARCHAR(255),
    visibility VARCHAR(32) NOT NULL,
    video_url VARCHAR(255),
    thumbnail_url VARCHAR(255),
    channel_name VARCHAR(255),
    channel_picture_url VARCHAR(255),
    uploaded_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    user_id BIGINT,
    view_count BIGINT NOT NULL DEFAULT 0,
    upload_status VARCHAR(32) NOT NULL,
    upload_id VARCHAR(255)
) ENGINE=InnoDB;

CREATE TABLE tags (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(64) NOT NULL UNIQUE,
    usage_count BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE video_tags (
    video_id BIGINT NOT NULL,
    tag_id BIGINT NOT NULL,
    PRIMARY KEY (video_id, tag_id),
    CONSTRAINT fk_video_tags_video
        FOREIGN KEY (video_id) REFERENCES videos(id) ON DELETE CASCADE,
    CONSTRAINT fk_video_tags_tag
        FOREIGN KEY (tag_id) REFERENCES tags(id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE videoresolutions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    video_id BIGINT NOT NULL,
    resolution INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    output_url VARCHAR(255),
    created_at DATETIME(6),
    updated_at DATETIME(6),
    CONSTRAINT fk_video_resolution_video
        FOREIGN KEY (video_id) REFERENCES videos(id) ON DELETE CASCADE
) ENGINE=InnoDB;
