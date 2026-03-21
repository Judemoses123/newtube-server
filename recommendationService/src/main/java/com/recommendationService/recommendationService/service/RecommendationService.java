package com.recommendationService.recommendationService.service;

import com.recommendationService.recommendationService.client.UserClient;
import com.recommendationService.recommendationService.dto.RecommendedVideoDto;
import com.recommendationService.recommendationService.dto.UserDto;
import com.recommendationService.recommendationService.entity.Tag;
import com.recommendationService.recommendationService.entity.Video;
import com.recommendationService.recommendationService.repository.VideoRepository;
import com.recommendationService.recommendationService.repository.WatchSessionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class RecommendationService {

    private final VideoRepository videoRepository;
    private final WatchSessionRepository watchSessionRepository;
    private final UserClient userClient;

    public RecommendationService(VideoRepository videoRepository, WatchSessionRepository watchSessionRepository, UserClient userClient) {
        this.videoRepository = videoRepository;
        this.watchSessionRepository = watchSessionRepository;
        this.userClient = userClient;
    }

    // API 1: General recommendations (homepage/feed)
    public List<RecommendedVideoDto> getGeneralRecommendations(List<String> tags, int limit) {
        Pageable pageable = PageRequest.of(0, limit);

        // Pass null for excludeId since there is no "current" video on the homepage
        List<Video> videos = (tags == null || tags.isEmpty()) ? videoRepository.findTrending(null, pageable) : videoRepository.findTrendingByTags(tags, null, pageable);

        return videos.stream().map(this::toDto).collect(Collectors.toList());
    }

    public List<RecommendedVideoDto> getRelatedRecommendations(Long currentVideoId, String token, int limit) {
        Video current = videoRepository.findById(currentVideoId).orElseThrow(() -> new IllegalArgumentException("Video not found: " + currentVideoId));

        List<String> currentTags = current.getTags().stream().map(Tag::getName).collect(Collectors.toList());

        List<Video> byTagOverlap = videoRepository.findByTagOverlapExcluding(currentTags, currentVideoId, PageRequest.of(0, limit * 2));
        List<Video> fromSameUser = videoRepository.findMoreFromUser(current.getUserId(), currentVideoId, PageRequest.of(0, limit));

        List<Long> recentlyWatchedIds = new ArrayList<>();
        if (token != null && !token.trim().isEmpty()) {
            try {
                UserDto user = userClient.getCurrentUser(token);
                if (user != null && user.getUserId() != null) {
                    LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
                    recentlyWatchedIds = watchSessionRepository.findRecentlyWatchedVideoIds(user.getUserId(), thirtyDaysAgo);
                }
            } catch (Exception e) {
                System.err.println("Failed to get current user: " + e.getMessage());
            }
        }

        List<Video> personalizedBoost = recentlyWatchedIds.stream().map(videoRepository::findById).flatMap(Optional::stream).filter(v -> !v.getId().equals(currentVideoId)) // Exclude current
                .limit(limit).collect(Collectors.toList());

        List<Video> merged = Stream.of(byTagOverlap, fromSameUser, personalizedBoost).flatMap(List::stream).filter(v -> !v.getId().equals(currentVideoId)) // Safety check
                .distinct().limit(limit).collect(Collectors.toList());

        // FALLBACK FIX: Exclude the current video here
        if (merged.size() < limit) {
            int remaining = limit - merged.size();
            List<Video> trending = videoRepository.findTrending(currentVideoId, PageRequest.of(0, remaining));
            merged = Stream.concat(merged.stream(), trending.stream()).distinct().limit(limit).collect(Collectors.toList());
        }

        return merged.stream().map(this::toDto).collect(Collectors.toList());
    }

    private RecommendedVideoDto toDto(Video v) {
        RecommendedVideoDto dto = new RecommendedVideoDto();
        dto.setId(v.getId());
        dto.setVideoTitle(v.getTitle());
        dto.setThumbnailUrl(v.getThumbnailUrl());
        dto.setViewCount(v.getViewCount());
        dto.setVideoDuration(v.getVideoDuration());
        dto.setUploadedAt(v.getUploadedAt());
        dto.setUserId(v.getUserId());
        dto.setChannelName(v.getChannelName());
        dto.setChannelPictureUrl(v.getChannelPictureUrl());
        return dto;
    }
}