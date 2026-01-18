package com.uploadMicroservice.uploadMicroservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UploadSessionDto {

    private String fileName;
    private Long fileSize;
    private String mimeType;

    private String title;
    private String description;
    private String visibility;
    private List<String> tags;
    private Long userId;
}
