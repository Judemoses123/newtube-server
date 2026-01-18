package com.splitterMicroservice.splitterMicroservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VideoUploadResult {
    private Long videoId;
    private String s3Key;
    private int resolution;
    private String status; // e.g. "READY" or "ENCODED"
}