package com.watchService.watchService.repository;

import com.watchService.watchService.entity.WatchSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WatchSessionRepository extends JpaRepository<WatchSession, Long> {
    Optional<WatchSession> findTopByUserIdAndVideoIdAndStatusOrderByLastUpdatedAtDesc(
            Long userId,
            Long videoId,
            WatchSession.Status status
    );

    Optional<WatchSession> findBySessionId(String sessionId);

    List<WatchSession> findByUserIdAndLastWatchedSecondGreaterThanOrderByLastUpdatedAtDesc(
            Long userId,
            Long minWatchedSeconds
    );

    List<WatchSession> findByUserIdAndStatusAndLastWatchedSecondGreaterThanOrderByLastUpdatedAtDesc(
            Long userId,
            WatchSession.Status status,
            Long minWatchedSeconds
    );

}
