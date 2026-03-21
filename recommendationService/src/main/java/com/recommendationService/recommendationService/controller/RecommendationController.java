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

    @GetMapping
    public List<RecommendedVideoDto> getGeneralRecommendations(
            @RequestParam(required = false) List<String> tags,
            @RequestParam(defaultValue = "20") int limit) {
        return recommendationService.getGeneralRecommendations(tags, limit);
    }

    @GetMapping("/{videoId}")
    public List<RecommendedVideoDto> getRelatedRecommendations(
            @PathVariable Long videoId,
            @CookieValue(value = "token", required = false) String token,
            @RequestParam(defaultValue = "10") int limit) {
        return recommendationService.getRelatedRecommendations(videoId, token, limit);
    }
}