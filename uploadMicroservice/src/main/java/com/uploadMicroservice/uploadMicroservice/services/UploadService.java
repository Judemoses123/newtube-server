package com.uploadMicroservice.uploadMicroservice.services;

import com.uploadMicroservice.uploadMicroservice.clients.UserClient;
import com.uploadMicroservice.uploadMicroservice.clients.VideoClient;
import com.uploadMicroservice.uploadMicroservice.dto.*;
import com.uploadMicroservice.uploadMicroservice.entities.UploadSession;
import com.uploadMicroservice.uploadMicroservice.repositories.UploadSessionRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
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

    private final UploadSessionRepository uploadSessionRepository;
    private final UserClient userClient;
    private final VideoClient videoClient;
    private final S3Client s3Client;
    private final String bucketName = "newtube-videos";

    public UploadService(UploadSessionRepository uploadSessionRepository,
                         UserClient userClient,
                         VideoClient videoClient,
                         S3Client s3Client) {
        this.uploadSessionRepository = uploadSessionRepository;
        this.userClient = userClient;
        this.videoClient = videoClient;
        this.s3Client = s3Client;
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
        int partSize = 10 * 1024 * 1024; // 10 MB
        int totalParts = (int) Math.ceil((double) uploadSession.getFileSize() / partSize);

        S3Presigner presigner = S3Presigner.create();
        List<String> presignedUrls = new ArrayList<>();

        for (int i = 1; i <= totalParts; i++) {
            UploadPartRequest uploadPartRequest = UploadPartRequest.builder()
                    .bucket(bucketName)
                    .key(objectKey)
                    .uploadId(uploadId)
                    .partNumber(i)
                    .build();

            PresignedUploadPartRequest presignedRequest = presigner.presignUploadPart(r -> r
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

        System.out.println("SETTING VIDEO TO 5");
        videoClient.uploadProgressStatus(videoId, new VideoProgressUpdate(5));

        // Step 7: Return presigned URLs and metadata
        return ResponseEntity.ok(Map.of(
                "message", "Upload session created successfully",
                "uploadId", uploadId,
                "videoId", videoId,
                "uploadUrls", presignedUrls,
                "key", objectKey
        ));
    }

    public VideoDto completeUpload(CompleteUploadRequest request) throws RuntimeException {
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

            // 4. Call S3 to finalize the multipart upload
            CompleteMultipartUploadResponse response = s3Client.completeMultipartUpload(completeRequest);

            // 5. Update your UploadSession in DB
            UploadSession uploadSession = uploadSessionRepository.findByUploadId(request.getUploadId())
                    .orElseThrow(() -> new RuntimeException("Upload session not found for ID: " + request.getUploadId()));

            uploadSession.setStatus("COMPLETED");
            uploadSessionRepository.save(uploadSession);

            VideoDto video = videoClient.completeVideo(
                    uploadSession.getVideoId(),
                    response.key()
            );
            System.out.println("SETTING VIDEO TO 15");

            videoClient.uploadProgressStatus(video.getId(), new VideoProgressUpdate(15));


            return video;

        } catch (S3Exception e) {
            System.err.println("S3 Error completing upload: " + e.awsErrorDetails().errorMessage());
            throw e;
        } catch (Exception e) {
            System.err.println("Unexpected error completing upload: " + e.getMessage());
            throw new RuntimeException("Upload completion failed", e);
        }
    }


    public UploadSession getUploadSession(Long uploadId) {
        return uploadSessionRepository.findById(uploadId)
                .orElseThrow(() -> new RuntimeException("Upload session not found with ID: " + uploadId));
    }
}
