package com.videoMicroservice.videoMicroservice.repositories;

import com.videoMicroservice.videoMicroservice.entities.Tag;
import com.videoMicroservice.videoMicroservice.entities.Video;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TagRepository extends JpaRepository<Tag, Long> {
    Optional<Tag> findByName(String name);

    @Query("""
            SELECT DISTINCT v FROM Video v
            JOIN v.tags t
            WHERE t.name IN :tags
            AND v.uploadStatus = 'READY'
            AND v.visibility = 'PUBLIC'
            """)
    List<Video> findByTags(@Param("tags") List<String> tags);

    List<Tag> findTop20ByOrderByUsageCountDesc();
}

