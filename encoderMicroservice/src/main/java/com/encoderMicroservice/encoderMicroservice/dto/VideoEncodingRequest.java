package com.encoderMicroservice.encoderMicroservice.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class VideoEncodingRequest {
    private Long videoId;
    private String s3Key;
    private String bucketName;
    private Long userId;
    private LocalDateTime createdAt;
}
