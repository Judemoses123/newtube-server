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
    private Long id;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String fileName;

    private Long fileSize;

    private String mimeType;

    private String visibility;

    private String videoUrl;

    private String thumbnailUrl;

    private String channelName;

    private String channelPictureUrl;

    private LocalDateTime uploadedAt = LocalDateTime.now();

    private LocalDateTime updatedAt;

    private Long userId;

    @Column(nullable = false)
    private Long viewCount = 0L;

    @ManyToMany
    @JoinTable(
            name = "video_tags",
            joinColumns = @JoinColumn(name = "video_id"),
            inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    private Set<Tag> tags = new HashSet<>();

    private String uploadStatus; // e.g. "INITIATED", "UPLOADING", "COMPLETED"

    private String uploadId; // e.g. AWS S3 upload session ID, if relevant
}
