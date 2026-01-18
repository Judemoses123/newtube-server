package com.watchService.watchService.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;

import com.watchService.watchService.entity.WatchSession;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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
    private Long userId;
    private String channelName;
    private String channelPictureUrl;

}
