package com.recommendationService.recommendationService.service;

import com.recommendationService.recommendationService.dto.RecommendedVideoDto;
import com.recommendationService.recommendationService.entity.Video;
import com.recommendationService.recommendationService.repository.VideoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Stream;

@Service
public class RecommendationService {

    private final VideoRepository videoRepository;

    public RecommendationService(VideoRepository videoRepository) {
        this.videoRepository = videoRepository;
    }

    public List<RecommendedVideoDto> getRecommendations(List<String> tags) {

        List<Video> trending;

        if (tags == null || tags.isEmpty()) {
            trending = videoRepository.findTrending(PageRequest.of(0, 30));
        } else {
            trending = videoRepository.findTrendingByTags(tags, PageRequest.of(0, 30));
        }

        return trending.stream()
                .limit(20)
                .map(this::toDto)
                .toList();
    }


    public List<RecommendedVideoDto> getRelatedRecommendations(Long videoId) {

        Video current = videoRepository.findById(videoId)
                .orElseThrow();

        List<Video> fromSameUser =
                videoRepository.findMoreFromUser(
                        current.getUserId(),
                        videoId,
                        PageRequest.of(0, 5)
                );

        List<Video> trending =
                videoRepository.findTrending(PageRequest.of(0, 15));

        return Stream.concat(fromSameUser.stream(), trending.stream())
                .distinct()
                .limit(20)
                .map(this::toDto)
                .toList();
    }


    private RecommendedVideoDto toDto(Video v) {
        RecommendedVideoDto dto = new RecommendedVideoDto();

        dto.setId(v.getId());
        dto.setVideoTitle(v.getTitle());
        dto.setThumbnailUrl(v.getThumbnailUrl());
//        dto.setThumbnailUrl("https://i.sstatic.net/PtbGQ.png");

        dto.setViewCount(v.getViewCount());
        dto.setUploadedAt(v.getUploadedAt());

        // TEMP until user service exists
        dto.setUserId(v.getUserId());
        dto.setChannelName(v.getChannelName());
        dto.setChannelPictureUrl(v.getChannelPictureUrl());

        return dto;
    }

}
