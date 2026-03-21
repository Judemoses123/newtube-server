package com.watchService.watchService.entity;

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
    private String thumbnailUrl;
    private Long viewCount;
    private Double videoDuration;
    private String visibility;
    private LocalDateTime uploadedAt;

    private Long userId;
    private String channelName;
    private String channelPictureUrl;

}
