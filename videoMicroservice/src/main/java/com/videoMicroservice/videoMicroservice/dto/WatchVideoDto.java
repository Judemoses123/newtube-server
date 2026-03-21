package com.videoMicroservice.videoMicroservice.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WatchVideoDto {

    private Long videoId;
    private String title;
    private String description;
    private String visibility;

    private String hlsUrl;

    private Long userId;
    private String channelName;
    private String channelPictureUrl;

    private Long viewCount;
    private Double videoDuration;
    private LocalDateTime uploadedAt;

    private List<Integer> availableResolutions;
    private String defaultQuality; // "AUTO"
}
