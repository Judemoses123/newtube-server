package com.recommendationService.recommendationService.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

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

    private Double videoDuration;

    private String thumbnailUrl;

    private String channelName;

    private String channelPictureUrl;

    private LocalDateTime uploadedAt;

    private String visibility;

    private String uploadStatus;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "video_tags",
            joinColumns = @JoinColumn(name = "video_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    private Set<Tag> tags = new HashSet<>();

}
