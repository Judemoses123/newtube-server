package com.watchService.watchService.dto;

import java.time.LocalDateTime;
import java.util.List;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WatchVideoResponseDto {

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
