package com.encoderMicroservice.encoderMicroservice.dto;

import lombok.*;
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