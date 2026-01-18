package com.videoMicroservice.videoMicroservice.repositories;

import com.videoMicroservice.videoMicroservice.entities.VideoResolution;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VideoResolutionRepository extends JpaRepository<VideoResolution, Long> {
    List<VideoResolution> findByVideoId(Long videoId);

    Optional<VideoResolution> findByVideoIdAndResolution(Long videoId, Integer resolution);

    boolean existsByVideoIdAndStatus(Long videoId, VideoResolution.Status status);

    List<VideoResolution> findByVideoIdAndStatusOrderByResolutionDesc(
            Long videoId,
            VideoResolution.Status status
    );

}

