package com.encoderMicroservice.encoderMicroservice.client;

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
}

