package com.videoMicroservice.videoMicroservice.repositories;

import com.videoMicroservice.videoMicroservice.entities.Video;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VideoRepository extends JpaRepository<Video, Long> {
    @Query("""
            SELECT DISTINCT v
            FROM Video v
            LEFT JOIN v.tags t
            WHERE (:q IS NULL OR LOWER(v.title) LIKE LOWER(CONCAT('%', :q, '%')))
            AND (:userId IS NULL OR v.userId = :userId)
            AND (:tags IS NULL OR t.name IN :tags)
            """)
    List<Video> searchVideos(
            @Param("q") String q,
            @Param("tags") List<String> tags,
            @Param("userId") Long userId
    );

    List<Video> findTop10ByTitleContainingIgnoreCase(String title);

}
