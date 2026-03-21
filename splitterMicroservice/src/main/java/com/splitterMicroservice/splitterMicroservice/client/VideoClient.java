package com.splitterMicroservice.splitterMicroservice.client;

import com.splitterMicroservice.splitterMicroservice.dto.VideoProgressUpdate;
import com.splitterMicroservice.splitterMicroservice.dto.VideoResolutionDto;
import com.splitterMicroservice.splitterMicroservice.dto.VideoUploadResult;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@FeignClient(name = "VIDEO-SERVICE")
public interface VideoClient {

    @PostMapping("/{videoId}/ready")
    Boolean markVideoReady(@PathVariable("videoId") Long videoId, VideoUploadResult resultDto);

    @PostMapping("/resolution/initiate")
    void initiateVideoResolution(@RequestBody VideoResolutionDto dto);

    @PostMapping("/resolution/save")
    VideoResolutionDto saveVideoResolution(VideoResolutionDto videoResolution);

    @GetMapping("/resolutions")
    List<VideoResolutionDto> getAllResolutions(@RequestParam("videoId") Long videoId);

    @PostMapping("/{videoId}/status")
    Void uploadProgressStatus(
            @PathVariable("videoId") Long videoId,
            @RequestBody VideoProgressUpdate request);

    @PostMapping("/{videoId}/failed")
    void markVideoFailed(@PathVariable("videoId") Long videoId);
}