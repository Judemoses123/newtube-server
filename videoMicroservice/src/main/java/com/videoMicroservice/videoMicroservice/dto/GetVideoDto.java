package com.videoMicroservice.videoMicroservice.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class GetVideoDto {

    private Long id;
    private String videoTitle;

    private String thumbnailUrl;

    private Long viewCount;
    private Double videoDuration;
    private LocalDateTime uploadedAt;

    private Long userId;
    private String channelName;
    private String channelPictureUrl;
}
