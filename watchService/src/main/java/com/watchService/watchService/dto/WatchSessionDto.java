package com.watchService.watchService.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import com.watchService.watchService.entity.WatchSession;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class WatchSessionDto {

    private String sessionId;
    private Long videoId;
    private Long lastWatchedSecond;
    private WatchSession.Status status;

    private String thumbnailUrl;
    private Long viewCount;
    private Double videoDuration;
    private LocalDateTime uploadedAt;
    private Long userId;
    private String channelName;
    private String channelPictureUrl;

    /** Denormalized for history UI (matches frontend VideoCard `videoTitle`). */
    private String videoTitle;

}
