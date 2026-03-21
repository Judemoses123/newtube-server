package com.recommendationService.recommendationService.repository;

import com.recommendationService.recommendationService.entity.Video;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface VideoRepository extends JpaRepository<Video, Long> {

    // More from same uploader (already good)
    @Query("""
                SELECT v FROM Video v
                WHERE v.uploadStatus = 'READY'
                  AND v.visibility = 'PUBLIC'
                  AND v.userId = :userId
                  AND v.id <> :videoId
                ORDER BY v.viewCount DESC, v.uploadedAt DESC
            """)
    List<Video> findMoreFromUser(@Param("userId") Long userId, @Param("videoId") Long videoId, Pageable pageable);

    @Query("""
                SELECT v FROM Video v
                WHERE v.uploadStatus = 'READY'
                  AND v.visibility = 'PUBLIC'
                  AND (:excludeId IS NULL OR v.id <> :excludeId)
                ORDER BY v.viewCount DESC, v.uploadedAt DESC
            """)
    List<Video> findTrending(@Param("excludeId") Long excludeId, Pageable pageable);

    @Query("""
                SELECT DISTINCT v 
                FROM Video v 
                LEFT JOIN v.tags t
                WHERE v.uploadStatus = 'READY'
                  AND v.visibility = 'PUBLIC'
                  AND (:excludeId IS NULL OR v.id <> :excludeId)
                  AND (:tags IS NULL OR t.name IN :tags)
                ORDER BY v.viewCount DESC, v.uploadedAt DESC
            """)
    List<Video> findTrendingByTags(
            @Param("tags") List<String> tags,
            @Param("excludeId") Long excludeId,
            Pageable pageable);

    // Tag overlap excluding current video (already good)
    @Query("""
                SELECT v FROM Video v
                LEFT JOIN v.tags t
                WHERE v.uploadStatus = 'READY'
                  AND v.visibility = 'PUBLIC'
                  AND v.id <> :currentId
                  AND t.name IN :tags
                GROUP BY v
                ORDER BY COUNT(t) DESC, v.viewCount DESC, v.uploadedAt DESC
            """)
    List<Video> findByTagOverlapExcluding(
            @Param("tags") List<String> tags,
            @Param("currentId") Long currentId,
            Pageable pageable);

    // NEW: Add this missing method for "all ready & public videos"
    @Query("""
                SELECT v FROM Video v
                WHERE v.uploadStatus = 'READY'
                  AND v.visibility = 'PUBLIC'
            """)
    List<Video> findAllReadyAndPublic();
}