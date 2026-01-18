package com.splitterMicroservice.splitterMicroservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class VideoSplitRequest {
    private Long videoId;
    private String s3Key;
    private String bucketName;
    private int resolution;
    private LocalDateTime createdAt;
}