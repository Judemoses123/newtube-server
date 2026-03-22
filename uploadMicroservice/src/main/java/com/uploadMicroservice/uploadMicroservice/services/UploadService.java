package com.uploadMicroservice.uploadMicroservice.services;

import com.uploadMicroservice.uploadMicroservice.clients.UserClient;
import com.uploadMicroservice.uploadMicroservice.clients.VideoClient;
import com.uploadMicroservice.uploadMicroservice.dto.*;
import com.uploadMicroservice.uploadMicroservice.entities.UploadSession;
import com.uploadMicroservice.uploadMicroservice.repositories.UploadSessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import feign.FeignException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedUploadPartRequest;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class UploadService {

    private static final Logger log = LoggerFactory.getLogger(UploadService.class);

    private final UploadSessionRepository uploadSessionRepository;
    private final UserClient userClient;
    private final VideoClient videoClient;
    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final String bucketName;

    public UploadService(UploadSessionRepository uploadSessionRepository,
                         UserClient userClient,
                         VideoClient videoClient,
                         S3Client s3Client,
                         S3Presigner s3Presigner,
                         @org.springframework.beans.factory.annotation.Value("${AWS_S3_BUCKET:newtube-videos}") String bucketName) {
        this.uploadSessionRepository = uploadSessionRepository;
        this.userClient = userClient;
        this.videoClient = videoClient;
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.bucketName = bucketName;
    }

    public ResponseEntity<?> createUploadSession(UploadSessionDto uploadSession, String token) {
        // Step 1: Validate & get user
        UserDto user = userClient.getCurrentUser(token);

        // Step 2: Initiate a new video record in the Video Service
        VideoDto videoDto = new VideoDto();
        videoDto.setTitle(uploadSession.getTitle());
        videoDto.setDescription(uploadSession.getDescription());
        videoDto.setFileName(uploadSession.getFileName());
        videoDto.setMimeType(uploadSession.getMimeType());
        videoDto.setFileSize(uploadSession.getFileSize());
        videoDto.setVisibility(uploadSession.getVisibility());
        videoDto.setTags(uploadSession.getTags());
        videoDto.setUserId(user.getUserId());
        videoDto.setUploadStatus("INITIATED");

        videoDto.setChannelName(user.getName());
        videoDto.setChannelPictureUrl(user.getChannelPictureUrl());

        // Save record in video service
        VideoDto createdVideo = videoClient.initiateVideo(videoDto);
        Long videoId = createdVideo.getId();

        // Step 3: Build proper S3 key structure
        // videos/{videoId}/raw/input.mp4
        String objectKey = String.format("videos/%d/raw/input.mp4", videoId);

        // Step 4: Create S3 multipart upload session
        CreateMultipartUploadRequest createRequest = CreateMultipartUploadRequest.builder()
                .bucket(bucketName)
                .key(objectKey)
                .contentType("video/mp4")
                .build();

        CreateMultipartUploadResponse createResponse = s3Client.createMultipartUpload(createRequest);
        String uploadId = createResponse.uploadId();

        // Step 5: Generate presigned URLs for each upload part
        // Using injected S3Presigner bean instead of creating inline (prevents resource leak)
        int partSize = 10 * 1024 * 1024; // 10 MB
        int totalParts = (int) Math.ceil((double) uploadSession.getFileSize() / partSize);

        List<String> presignedUrls = new ArrayList<>();

        for (int i = 1; i <= totalParts; i++) {
            UploadPartRequest uploadPartRequest = UploadPartRequest.builder()
                    .bucket(bucketName)
                    .key(objectKey)
                    .uploadId(uploadId)
                    .partNumber(i)
                    .build();

            PresignedUploadPartRequest presignedRequest = s3Presigner.presignUploadPart(r -> r
                    .signatureDuration(Duration.ofHours(1))
                    .uploadPartRequest(uploadPartRequest)
            );

            presignedUrls.add(presignedRequest.url().toString());
        }

        // Step 6: Store upload session metadata in DB
        UploadSession newUploadSession = new UploadSession(
                uploadSession.getFileName(),
                uploadSession.getFileSize(),
                uploadSession.getMimeType(),
                user.getUserId(),
                Instant.now(),
                "PENDING"
        );

        newUploadSession.setUploadId(uploadId);
        newUploadSession.setVideoId(videoId);

        uploadSessionRepository.save(newUploadSession);

        log.info("Upload session created for video {} (uploadId={})", videoId, uploadId);
        try {
            videoClient.uploadProgressStatus(videoId, new VideoProgressUpdate(5));
        } catch (Exception e) {
            log.warn("Failed to set initial progress for video {}: {}", videoId, e.getMessage());
        }

        // Step 7: Return presigned URLs and metadata
        return ResponseEntity.ok(Map.of(
                "message", "Upload session created successfully",
                "uploadId", uploadId,
                "videoId", videoId,
                "uploadUrls", presignedUrls,
                "key", objectKey
        ));
    }

    @Retryable(value = {S3Exception.class}, maxAttempts = 5, backoff = @Backoff(delay = 1000, multiplier = 2))
    public VideoDto completeUpload(CompleteUploadRequest request, String token) throws RuntimeException {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Authentication required to complete upload");
        }
        UserDto user = userClient.getCurrentUser(token);

        UploadSession ownedSession = uploadSessionRepository.findByUploadId(request.getUploadId())
                .orElseThrow(() -> new IllegalArgumentException("Upload session not found"));
        if (!ownedSession.getUserId().equals(user.getUserId())) {
            throw new SecurityException("This upload session does not belong to the signed-in user");
        }
        String expectedKey = String.format("videos/%d/raw/input.mp4", ownedSession.getVideoId());
        if (request.getKey() == null || !expectedKey.equals(request.getKey())) {
            throw new IllegalArgumentException("Object key does not match this upload session");
        }

        CompleteMultipartUploadResponse response = null;
        try {
            // 1. Convert parts into S3 CompletedPart objects
            List<CompletedPart> completedParts = request.getParts().stream()
                    .map(p -> CompletedPart.builder()
                            .partNumber(p.getPartNumber())
                            .eTag(p.getEtag())
                            .build())
                    .collect(Collectors.toList());

            // 2. Wrap them into a CompletedMultipartUpload object
            CompletedMultipartUpload completedMultipartUpload = CompletedMultipartUpload.builder()
                    .parts(completedParts)
                    .build();

            // 3. Build the CompleteMultipartUploadRequest
            CompleteMultipartUploadRequest completeRequest = CompleteMultipartUploadRequest.builder()
                    .bucket(bucketName)
                    .key(request.getKey())
                    .uploadId(request.getUploadId())
                    .multipartUpload(completedMultipartUpload)
                    .build();

            // 4. Call S3 to finalize the multipart upload (may fail and retry)
            response = s3Client.completeMultipartUpload(completeRequest);

            // 5. Update your UploadSession in DB
            UploadSession uploadSession = uploadSessionRepository.findByUploadId(request.getUploadId())
                    .orElseThrow(() -> new RuntimeException("Upload session not found for ID: " + request.getUploadId()));

            uploadSession.setStatus("COMPLETED");
            uploadSessionRepository.save(uploadSession);

            // 6. Tell Video Service to start the encoding pipeline
            VideoDto video;
            try {
                video = videoClient.completeVideo(
                        uploadSession.getVideoId(),
                        response.key()
                );
            } catch (Exception feignEx) {
                log.error("VideoService failed to process completeVideo for {}. Rolling back S3 file.", uploadSession.getVideoId(), feignEx);
                // The S3 object is fully completed, so we must DELETE it, not abort multipart.
                try {
                    s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucketName).key(response.key()).build());
                    log.info("Successfully rolled back (deleted) orphaned S3 file: {}", response.key());
                } catch (Exception deleteEx) {
                    log.error("CRITICAL: Failed to delete orphaned S3 file {}: {}", response.key(), deleteEx.getMessage());
                }
                
                uploadSession.setStatus("FAILED");
                uploadSessionRepository.save(uploadSession);
                throw new RuntimeException("Downstream processing failed, S3 file rolled back.", feignEx);
            }

            log.info("Upload completed for video {} — progress set to 15%", video.getId());

            try {
                videoClient.uploadProgressStatus(video.getId(), new VideoProgressUpdate(15));
            } catch (Exception e) {
                log.warn("Failed to set 15% progress for video {}: {}", video.getId(), e.getMessage());
            }

            return video;

        } catch (S3Exception e) {
            log.error("S3 Error completing upload: {}", e.awsErrorDetails().errorMessage());
            // Only abort if we never succeeded in completing it
            if (response == null) {
                abortMultipartUpload(request.getUploadId(), request.getKey());
            }
            throw e;
        } catch (Exception e) {
            log.error("Unexpected error completing upload: {}", e.getMessage());
            if (response == null) {
                abortMultipartUpload(request.getUploadId(), request.getKey());
            }
            throw new RuntimeException("Upload completion failed", e);
        }
    }

    /**
     * Abort a failed multipart upload to prevent orphaned S3 parts from accumulating.
     */
    private void abortMultipartUpload(String uploadId, String key) {
        try {
            if (uploadId != null && key != null) {
                s3Client.abortMultipartUpload(AbortMultipartUploadRequest.builder()
                        .bucket(bucketName)
                        .key(key)
                        .uploadId(uploadId)
                        .build());
                log.info("Aborted multipart upload: uploadId={}, key={}", uploadId, key);
            }
        } catch (Exception abortEx) {
            log.warn("Failed to abort multipart upload (uploadId={}, key={}): {}", uploadId, key, abortEx.getMessage());
        }
    }

    public UploadSession getUploadSession(Long uploadId) {
        return uploadSessionRepository.findById(uploadId)
                .orElseThrow(() -> new RuntimeException("Upload session not found with ID: " + uploadId));
    }

    /**
     * Garbage collect abandoned multipart uploads that have been sitting 
     * in PENDING state for over 24 hours.
     */
    @Scheduled(cron = "0 0 * * * *") // Run at the top of every hour
    public void cleanupAbandonedUploads() {
        log.info("Starting cleanup of abandoned PENDING upload sessions...");
        Instant threshold = Instant.now().minus(Duration.ofHours(24));
        
        List<UploadSession> abandoned = uploadSessionRepository.findByStatusAndCreatedAtBefore("PENDING", threshold);
        if (abandoned.isEmpty()) {
            return;
        }

        for (UploadSession session : abandoned) {
            String objectKey = String.format("videos/%d/raw/input.mp4", session.getVideoId());
            abortMultipartUpload(session.getUploadId(), objectKey);
            
            session.setStatus("FAILED");
            uploadSessionRepository.save(session);
            
            try {
                videoClient.markVideoFailed(session.getVideoId());
            } catch (Exception e) {
                log.warn("Failed to notify video-service of GC for video {}: {}", session.getVideoId(), e.getMessage());
            }
            
            log.info("Garbage collected and FAILED abandoned upload session {}", session.getId());
        }
    }
}
