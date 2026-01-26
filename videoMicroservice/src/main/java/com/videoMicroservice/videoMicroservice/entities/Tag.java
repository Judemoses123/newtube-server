package com.videoMicroservice.videoMicroservice.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "tags",
        uniqueConstraints = @UniqueConstraint(columnNames = "name"),
        indexes = {
                @Index(name = "idx_tag_name", columnList = "name")
        }
)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Tag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String name;

    @Column(name = "usage_count", nullable = false)
    private Long usageCount = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public void incrementUsage() {
        this.usageCount = this.usageCount == null ? 1 : this.usageCount + 1;
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
