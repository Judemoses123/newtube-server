package com.recommendationService.recommendationService.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
@Entity
@Table(name = "videos")
@Getter
@NoArgsConstructor
public class Video {

    @Id
    private Long id;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private Long viewCount;

    private String thumbnailUrl;

    private String channelName;

    private String channelPictureUrl;

    private LocalDateTime uploadedAt;

    private String visibility;

    private String uploadStatus;



    // ❗ No setters — read-only model
}
