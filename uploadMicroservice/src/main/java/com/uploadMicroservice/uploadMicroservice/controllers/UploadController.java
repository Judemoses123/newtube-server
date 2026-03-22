package com.uploadMicroservice.uploadMicroservice.controllers;

import com.uploadMicroservice.uploadMicroservice.dto.CompleteUploadRequest;
import com.uploadMicroservice.uploadMicroservice.dto.UploadSessionDto;
import com.uploadMicroservice.uploadMicroservice.dto.VideoDto;
import com.uploadMicroservice.uploadMicroservice.services.UploadService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping(path = "")
public class UploadController {

    private static final Logger log = LoggerFactory.getLogger(UploadController.class);

    final UploadService uploadService;

    public UploadController(UploadService uploadService) {
        this.uploadService = uploadService;
    }

    @PostMapping("/initiate")
    public ResponseEntity<?> initiateUpload(
            @RequestBody UploadSessionDto uploadSessionDto,
            @CookieValue("token") String token
    ) {
        return uploadService.createUploadSession(uploadSessionDto, token);
    }

    @PostMapping("/complete")
    public ResponseEntity<?> completeUpload(
            @RequestBody CompleteUploadRequest request,
            @CookieValue("token") String token
    ) {
        try {
            log.info("Complete upload request received: uploadId={}, key={}", request.getUploadId(), request.getKey());

            VideoDto video = uploadService.completeUpload(request, token);

            if (video == null) {
                return ResponseEntity
                        .status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body(Map.of("error", "Failed to finalize upload"));
            }

            return ResponseEntity.ok(video);

        } catch (IllegalArgumentException e) {
            return ResponseEntity
                    .badRequest()
                    .body(Map.of("error", e.getMessage()));

        } catch (SecurityException e) {
            return ResponseEntity
                    .status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", e.getMessage()));

        } catch (Exception e) {
            log.error("Upload completion failed", e);
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Upload completion failed: " + e.getMessage()));
        }
    }
}
