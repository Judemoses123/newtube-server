package com.watchService.watchService.controller;

import com.watchService.watchService.client.VideoClient;
import com.watchService.watchService.dto.*;
import com.watchService.watchService.service.WatchService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("")
public class WatchController {

    private final WatchService watchService;

    public WatchController(WatchService watchService) {
        this.watchService = watchService;
    }

    @GetMapping("/{videoId}")
    public WatchVideoResponseDto getVideo(@PathVariable Long videoId, @CookieValue(value = "token", required = false) String token) {
        return watchService.getVideoForWatch(videoId, token);
    }

    @PostMapping("/{videoId}/view")
    public void addView(@PathVariable Long videoId) {
        watchService.recordView(videoId);
    }

    @PostMapping("/{videoId}/resume")
    public WatchSessionDto resumeVideo(@PathVariable Long videoId, @CookieValue(value = "token", required = false) String token) {
        return watchService.resumeWatch(videoId, token);
    }

    @PatchMapping("/session/{sessionId}/progress")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateProgress(
            @PathVariable String sessionId,
            @RequestBody WatchProgressUpdateRequestDto request
    ) {
        watchService.updateProgress(sessionId, request);
    }

    @PostMapping("/session/{sessionId}/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void completeWatch(@PathVariable String sessionId) {
        watchService.completeWatch(sessionId);
    }

    @GetMapping("/history")
    public List<WatchSessionDto> getHistory(@CookieValue(value = "token", required = false) String token) {
        return watchService.getHistory(token);
    }

    @GetMapping("/continue")
    public List<ContinueWatchingVideoDto> getContinue(@CookieValue(value = "token", required = false) String token) {
        return watchService.getContinue(token);
    }
}