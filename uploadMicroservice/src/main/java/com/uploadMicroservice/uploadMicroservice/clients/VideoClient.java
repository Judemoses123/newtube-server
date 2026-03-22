package com.uploadMicroservice.uploadMicroservice.clients;

import com.uploadMicroservice.uploadMicroservice.dto.VideoDto;
import com.uploadMicroservice.uploadMicroservice.dto.VideoProgressUpdate;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "VIDEO-SERVICE")
public interface VideoClient {

    @PostMapping("/initiate")
    VideoDto initiateVideo(@RequestBody VideoDto videoDto);

    @PostMapping("/{videoId}/complete")
    VideoDto completeVideo(@PathVariable("videoId") Long videoId, @RequestBody String key);

    @PostMapping("/{videoId}/status")
    Void uploadProgressStatus(
            @PathVariable("videoId") Long videoId,
            @RequestBody VideoProgressUpdate request);

    @PostMapping("/{videoId}/failed")
    void markVideoFailed(@PathVariable("videoId") Long videoId);
}
