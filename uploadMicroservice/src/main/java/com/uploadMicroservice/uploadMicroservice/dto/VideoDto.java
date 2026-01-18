
package com.uploadMicroservice.uploadMicroservice.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;


@Data
@NoArgsConstructor  // Generates a default no-args constructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class VideoDto {
    private Long id;

    private String fileName;

    private Long fileSize;

    private String mimeType;

    private String title;

    private String description;

    private String visibility;

    private Long userId;

    private String channelName;

    private String channelPictureUrl;

    private String uploadStatus; // e.g. "INITIATED", "UPLOADING", "COMPLETED"

    private List<String> tags;

    private String uploadId; // e.g. AWS S3 upload session ID, if relevant

    private String videoUrl;

    private String thumbnailUrl;

    private LocalDateTime uploadedAt;

    private LocalDateTime updatedAt;

}
