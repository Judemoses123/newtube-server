package com.watchService.watchService.dto;

public class VideoResolutionDto {

    private Long videoId;
    private int resolution;      // 1080, 720, 360
    private String outputUrl;    // videos/{id}/hls/{res}p/master.m3u8
    private String status;       // DONE / PENDING

    // getters / setters
}
