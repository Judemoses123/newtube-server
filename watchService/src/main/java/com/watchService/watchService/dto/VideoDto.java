package com.watchService.watchService.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties
@Builder
public class VideoDto {

    private Long id;
    private String title;
    private String description;
    private String videoUrl;     // master.m3u8 S3 key
    private String uploadStatus; // COMPLETED, PROCESSING
    private Long userId;

    // getters / setters
}
