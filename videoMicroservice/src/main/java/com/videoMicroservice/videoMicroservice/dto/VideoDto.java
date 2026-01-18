package com.videoMicroservice.videoMicroservice.dto;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class VideoDto {
    private Long Id;

    private String fileName;

    private Long fileSize;

    private String mimeType;

    private String title;

    private String description;

    private String visibility;

    private Long userId;

    private Long viewCount;

    private String uploadStatus; // e.g. "INITIATED", "UPLOADING", "COMPLETED"

    private String uploadId; // e.g. AWS S3 upload session ID, if relevant
    private String channelName;
    private String channelPictureUrl;

    private List<String> tags;

    public VideoDto(Long Id, String fileName, Long fileSize, String mimeType, String title, String description, String visibility, Long userId) {
        this.Id = Id;
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.mimeType = mimeType;
        this.title = title;
        this.description = description;
        this.visibility = visibility;
        this.userId = userId;
    }
}
