package com.watchService.watchService.entity;

import com.watchService.watchService.dto.WatchSessionDto;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(
        indexes = {
                @Index(name = "idx_watch_session_video", columnList = "videoId"),
                @Index(name = "idx_watch_session_user", columnList = "userId"),
                @Index(name = "idx_watch_session_session", columnList = "sessionId")
        }
)
public class WatchSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String sessionId;

    @Column(nullable = false)
    private Long videoId;

    @Column
    private Long userId;

    @Column(nullable = false)
    private Long lastWatchedSecond = 0L;

    @Column(nullable = false)
    private Long watchedSeconds = 0L;

    @Column
    private Double videoDuration;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.IN_PROGRESS;

    @Column(nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(nullable = false)
    private Boolean viewCounted = false;

    @Column
    private LocalDateTime lastUpdatedAt;

    @Column
    private LocalDateTime endedAt;

    public enum Status {
        IN_PROGRESS,
        COMPLETED,
        ABANDONED
    }

}
