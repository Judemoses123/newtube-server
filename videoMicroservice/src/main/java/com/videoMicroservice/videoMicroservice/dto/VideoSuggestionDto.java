package com.videoMicroservice.videoMicroservice.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class VideoSuggestionDto {
    private Long id;
    private String title;
}