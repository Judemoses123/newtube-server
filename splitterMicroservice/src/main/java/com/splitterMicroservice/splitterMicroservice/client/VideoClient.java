package com.splitterMicroservice.splitterMicroservice.client;

import com.splitterMicroservice.splitterMicroservice.dto.VideoResolutionDto;
import com.splitterMicroservice.splitterMicroservice.dto.VideoUploadResult;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "VIDEO-SERVICE")
public interface VideoClient {

    @PostMapping("/{videoId}/ready")
    Boolean markVideoReady(@PathVariable("videoId") Long videoId, VideoUploadResult resultDto);

    @PostMapping("/resolution/save")
    VideoResolutionDto saveVideoResolution(VideoResolutionDto videoResolution);

    @GetMapping("/resolution/pending")
    List<VideoResolutionDto> getPendingResolutions(@RequestParam("videoId") Long videoId);

    @GetMapping("/resolutions")
    List<VideoResolutionDto> getAllResolutions(@RequestParam("videoId") Long videoId);
}
