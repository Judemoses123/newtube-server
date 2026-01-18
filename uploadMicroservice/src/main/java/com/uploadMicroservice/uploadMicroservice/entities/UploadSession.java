package com.uploadMicroservice.uploadMicroservice.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class UploadSession {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String fileName;
    private Long fileSize;
    private String mimeType;

    private Long userId;
    private Instant createdAt;
    private String status;

    private String uploadId;
    private Long videoId;

    public UploadSession(String fileName, Long fileSize, String mimeType, Long userId, Instant createdAt, String status) {
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.mimeType = mimeType;
        this.userId = userId;
        this.createdAt = createdAt;
        this.status = status;
    }

}
