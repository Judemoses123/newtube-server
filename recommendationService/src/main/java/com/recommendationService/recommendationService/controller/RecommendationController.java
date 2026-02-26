package com.recommendationService.recommendationService.controller;

import com.recommendationService.recommendationService.dto.RecommendedVideoDto;
import com.recommendationService.recommendationService.service.RecommendationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("")
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping()
    public List<RecommendedVideoDto> recommend(
            @RequestParam(required = false) List<String> tags) {   // ← PUT TAGS HERE
        return recommendationService.getRecommendations(tags);
    }

    @GetMapping("/{videoId}")
    public List<RecommendedVideoDto> recommendRelated(
            @PathVariable Long videoId
    ) {
        return recommendationService.getRelatedRecommendations(videoId);
    }
}