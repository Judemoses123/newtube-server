package com.watchService.watchService.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WatchProgressUpdateRequestDto {
    private Long lastWatchedSecond;
}