package com.watchService.watchService.dto;

public class WatchVideoRequestDto {

    private Long videoId;

    // Optional hints (not mandatory now)
    private Integer preferredResolution; // 1080, 720, etc
    private Boolean autoplay;

    // Optional playback context
    private String device;   // WEB, MOBILE, TV
    private Integer ttl;     // presigned URL TTL (seconds)

    // getters / setters
}