package com.videoMicroservice.videoMicroservice.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "videoresolutions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VideoResolution {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long videoId;
    private Integer resolution;

    @Enumerated(EnumType.STRING)
    private Status status;

    private String outputUrl;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public enum Status {
        PENDING, PROCESSING, DONE, FAILED
    }

}
