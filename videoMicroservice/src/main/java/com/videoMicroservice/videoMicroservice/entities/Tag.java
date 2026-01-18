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

    @Column(unique = true, nullable = false, length = 64)
    private String name;

    private Long usageCount = 0L;

    private LocalDateTime createdAt = LocalDateTime.now();

    public void incrementUsage() {
        this.usageCount = this.usageCount == null ? 1 : this.usageCount + 1;
    }
}
