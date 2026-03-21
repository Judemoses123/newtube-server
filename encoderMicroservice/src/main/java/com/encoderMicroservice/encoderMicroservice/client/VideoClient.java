package com.encoderMicroservice.encoderMicroservice.client;

import com.encoderMicroservice.encoderMicroservice.dto.VideoDurationUpdate;
import com.encoderMicroservice.encoderMicroservice.dto.VideoProgressUpdate;
import com.encoderMicroservice.encoderMicroservice.dto.VideoResolutionDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "VIDEO-SERVICE")
public interface VideoClient {

    @PostMapping("/resolution/initiate")
    VideoResolutionDto initiateVideoResolution(VideoResolutionDto videoResolution);

    @PostMapping("/{videoId}/status")
    Void uploadProgressStatus(
            @PathVariable("videoId") Long videoId,
            @RequestBody VideoProgressUpdate request);

    @PostMapping("/{videoId}/duration")
    void updateVideoDuration(
            @PathVariable("videoId") Long videoId,
            @RequestBody VideoDurationUpdate update
    );

    @PostMapping("/{videoId}/target-count")
    void setTargetResolutionCount(@PathVariable("videoId") Long videoId, @RequestBody Integer count);

    @PostMapping("/{videoId}/failed")
    void markVideoFailed(@PathVariable("videoId") Long videoId);
}

