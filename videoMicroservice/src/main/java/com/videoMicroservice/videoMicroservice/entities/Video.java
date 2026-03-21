package com.videoMicroservice.videoMicroservice.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "videos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Video {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "file_name")
    private String fileName;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "mime_type")
    private String mimeType;

    @Column(nullable = false)
    private String visibility;

    @Column(name = "video_url")
    private String videoUrl;

    @Column(name = "thumbnail_url")
    private String thumbnailUrl;

    @Column(name = "channel_name")
    private String channelName;

    @Column(name = "channel_picture_url")
    private String channelPictureUrl;

    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private LocalDateTime uploadedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private Long viewCount = 0L;

    @Column(name = "video_duration")
    private Double videoDuration;

    @ManyToMany
    @JoinTable(
            name = "video_tags",
            joinColumns = @JoinColumn(name = "video_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    private Set<Tag> tags = new HashSet<>();

    @Column(name = "upload_id")
    private String uploadId;

    @Column(name = "upload_status")
    private String uploadStatus = "INITIATED";

    @Column(name = "upload_percentage")
    private Integer uploadPercentage = 0;

    @Column(name = "target_res_count")
    private Integer targetResolutionCount = 0;

    @Column(name = "processed_res_count")
    private Integer processedResolutionCount = 0;

    @PrePersist
    void onCreate() {
        uploadedAt = LocalDateTime.now();
        updatedAt = uploadedAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

