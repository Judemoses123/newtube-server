package com.recommendationService.recommendationService.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RecommendedVideoDto {

    private Long id;
    private String videoTitle;

    private String thumbnailUrl;

    private Long viewCount;
    private Double videoDuration;
    private LocalDateTime uploadedAt;

    private Long userId;

    private String channelName;        // derived from userId for now
    private String channelPictureUrl;  // placeholder for now

    // getters / setters
}
