package com.watchService.watchService.client;

import com.watchService.watchService.dto.VideoDto;
import com.watchService.watchService.dto.WatchVideoResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@FeignClient(name = "VIDEO-SERVICE")
public interface VideoClient {

    @GetMapping("/{videoId}")
    WatchVideoResponseDto getWatchData(@PathVariable("videoId") Long videoId);

    @PostMapping("/{videoId}/view")
    void incrementViewCount(@PathVariable("videoId") Long videoId);

}
