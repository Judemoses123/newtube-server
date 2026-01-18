package com.watchService.watchService.repository;

import com.watchService.watchService.entity.Video;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VideoRepository extends JpaRepository<Video, Long> {

    List<Video> findByIdIn(List<Long> ids);
}
