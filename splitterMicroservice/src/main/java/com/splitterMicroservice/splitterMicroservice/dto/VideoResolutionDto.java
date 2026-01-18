package com.splitterMicroservice.splitterMicroservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@Builder
public class VideoResolutionDto {

    private Long id; // optional - depending on your entity
    private Long videoId;

    private Integer resolution; // like 1080, 720, 360

    private String status; // PENDING, PROCESSING, DONE, FAILED

    private String outputUrl; // child m3u8 URL (e.g. /videos/12/hls/720p/master.m3u8)
}