package com.recommendationService.recommendationService.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor
@Table(name = "watch_sessions")
public class WatchSession {

    @Id
    private Long id;

    @Column(name = "session_id")
    private String sessionId;

    @Column(name = "video_id")
    private Long videoId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "last_watched_second")
    private Long lastWatchedSecond = 0L;

    @Column(name = "watched_seconds")
    private Long watchedSeconds = 0L;

    @Column(name = "video_duration")
    private Double videoDuration;

    @Enumerated(EnumType.STRING)
    private Status status = Status.IN_PROGRESS;

    private LocalDateTime startedAt;
    private LocalDateTime lastUpdatedAt;
    private LocalDateTime endedAt;

    @Column(name = "view_counted")
    private Boolean viewCounted = false;

    public enum Status {
        IN_PROGRESS, COMPLETED, ABANDONED
    }

    public double getCompletionRatio() {
        if (videoDuration == null || videoDuration == 0) return 0;
        return (double) watchedSeconds / (videoDuration * 60); // assuming duration in minutes? Adjust if seconds
    }
}