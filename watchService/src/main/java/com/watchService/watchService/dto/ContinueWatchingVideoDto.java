package com.watchService.watchService.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ContinueWatchingVideoDto {

    private Long videoId;
    private String videoTitle;
    private String thumbnailUrl;
    private Long userId;
    private String channelName;
    private String channelPictureUrl;
    private Long viewCount;
    private Double videoDuration;
    private LocalDateTime uploadedAt;

    // WATCH-SPECIFIC
    private Long lastWatchedSecond;
    private double progressPercent;
}
