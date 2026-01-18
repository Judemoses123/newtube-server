package com.recommendationService.recommendationService.controller;

import com.recommendationService.recommendationService.dto.RecommendedVideoDto;
import com.recommendationService.recommendationService.service.RecommendationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping()
    public List<RecommendedVideoDto> recommend(){
        return recommendationService.getRecommendations();
    }

    @GetMapping("/{videoId}")
    public List<RecommendedVideoDto> recommendRelated(
            @PathVariable Long videoId
    ) {
        return recommendationService.getRelatedRecommendations(videoId);
    }
}
