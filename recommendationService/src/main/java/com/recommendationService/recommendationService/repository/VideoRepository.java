package com.recommendationService.recommendationService.repository;

import com.recommendationService.recommendationService.entity.Video;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.domain.Pageable;

import java.util.List;

public interface VideoRepository extends JpaRepository<Video, Long> {

    // More from same uploader
    @Query("""
                SELECT v FROM Video v
                WHERE v.uploadStatus = 'READY'
                  AND v.visibility = 'PUBLIC'
                  AND v.userId = :userId
                  AND v.id <> :videoId
                ORDER BY v.viewCount DESC, v.uploadedAt DESC
            """)
    List<Video> findMoreFromUser(@Param("userId") Long userId, @Param("videoId") Long videoId, Pageable pageable);

    // Trending / fallback
    @Query("""
                SELECT v FROM Video v
                WHERE v.uploadStatus = 'READY'
                AND v.visibility = 'PUBLIC'
                ORDER BY v.viewCount DESC, v.uploadedAt DESC
            """)
    List<Video> findTrending(Pageable pageable);

    // Trending with optional tag filter
    @Query("""
        SELECT DISTINCT v 
        FROM Video v 
        LEFT JOIN v.tags t
        WHERE v.uploadStatus = 'READY'
          AND v.visibility = 'PUBLIC'
          AND (:tags IS NULL OR t.name IN :tags)
        ORDER BY v.viewCount DESC, v.uploadedAt DESC
        """)
    List<Video> findTrendingByTags(
            @Param("tags") List<String> tags,
            Pageable pageable);
}
