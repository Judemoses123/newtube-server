package com.recommendationService.recommendationService.repository;

import com.recommendationService.recommendationService.entity.WatchSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface WatchSessionRepository extends JpaRepository<WatchSession, Long> {

    @Query("""
    SELECT ws.videoId 
    FROM WatchSession ws 
    WHERE ws.userId = :userId
      AND ws.startedAt >= :cutoffDate
      AND (ws.status = 'COMPLETED' 
           OR ws.watchedSeconds > (COALESCE(ws.videoDuration, 0) * 60 * 0.7))
    GROUP BY ws.videoId
    ORDER BY MAX(ws.startedAt) DESC
""")
    List<Long> findRecentlyWatchedVideoIds(
            @Param("userId") Long userId,
            @Param("cutoffDate") java.time.LocalDateTime cutoffDate
    );
}