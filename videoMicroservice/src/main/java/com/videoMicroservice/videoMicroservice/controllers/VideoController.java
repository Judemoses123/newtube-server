package com.videoMicroservice.videoMicroservice.controllers;

import com.videoMicroservice.videoMicroservice.dto.*;
import com.videoMicroservice.videoMicroservice.entities.Tag;
import com.videoMicroservice.videoMicroservice.entities.Video;
import com.videoMicroservice.videoMicroservice.entities.VideoResolution;
import com.videoMicroservice.videoMicroservice.repositories.TagRepository;
import com.videoMicroservice.videoMicroservice.repositories.VideoRepository;
import com.videoMicroservice.videoMicroservice.repositories.VideoResolutionRepository;
import com.videoMicroservice.videoMicroservice.services.KafkaService;
import jakarta.transaction.Transactional;
import org.apache.kafka.common.errors.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("")
public class VideoController {

    private final VideoRepository videoRepository;
    private final VideoResolutionRepository videoResolutionRepository;
    private final TagRepository tagRepository;
    private final KafkaService kafkaService;
    private final S3Client s3Client;

    public VideoController(VideoRepository videoRepository, KafkaService kafkaService, VideoResolutionRepository videoResolutionRepository, S3Client s3Client, TagRepository tagRepository) {
        this.videoRepository = videoRepository;
        this.kafkaService = kafkaService;
        this.videoResolutionRepository = videoResolutionRepository;
        this.s3Client = s3Client;
        this.tagRepository = tagRepository;
    }

    private String normalizeTag(String raw) {
        return raw
                .trim()
                .toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }

    @PostMapping("/initiate")
    public VideoDto initiateVideo(@RequestBody VideoDto videoDto) {
        Video newVideo = new Video();
        newVideo.setTitle(videoDto.getTitle());
        newVideo.setDescription(videoDto.getDescription());
        newVideo.setFileName(videoDto.getFileName());
        newVideo.setMimeType(videoDto.getMimeType());
        newVideo.setFileSize(videoDto.getFileSize());
        newVideo.setVisibility(videoDto.getVisibility());
        newVideo.setUploadedAt(LocalDateTime.now());
        newVideo.setUpdatedAt(LocalDateTime.now());
        newVideo.setUserId(videoDto.getUserId());
        newVideo.setUploadStatus("INITIATED");
        newVideo.setChannelName(videoDto.getChannelName());
        newVideo.setChannelPictureUrl(videoDto.getChannelPictureUrl());
        newVideo.setTags(new HashSet<>());

        // TAG LOGIC
        if (videoDto.getTags() != null && !videoDto.getTags().isEmpty()) {
            for (String rawTag : videoDto.getTags()) {

                String normalized = normalizeTag(rawTag);
                if (normalized.isBlank()) continue;

                Tag tag = tagRepository
                        .findByName(normalized)
                        .orElseGet(() -> {
                            Tag newTag = new Tag();
                            newTag.setName(normalized);
                            newTag.setUsageCount(0L);
                            return tagRepository.save(newTag);
                        });

                tag.incrementUsage();
                newVideo.getTags().add(tag);
            }
        }
        Video saved = videoRepository.save(newVideo);

        VideoDto response = new VideoDto();
        response.setId(saved.getId());
        response.setTitle(saved.getTitle());
        response.setDescription(saved.getDescription());
        response.setVisibility(saved.getVisibility());
        response.setUserId(saved.getUserId());
        response.setChannelName(saved.getChannelName());
        response.setChannelPictureUrl(saved.getChannelPictureUrl());

// 🔥 FLATTEN TAGS HERE
        response.setTags(
                saved.getTags()
                        .stream()
                        .map(Tag::getName)
                        .toList()
        );

        return response;

    }

    @PostMapping("/{videoId}/complete")
    public VideoDto completeVideo(@PathVariable Long videoId, @RequestBody String key) {
        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new RuntimeException("Video not found with ID: " + videoId));

        video.setUploadStatus("UPLOADING");
        video.setVideoUrl(key);
        videoRepository.save(video);
//        Video Processing Pipeline Starts Here
        VideoEncodingRequest request = new VideoEncodingRequest(
                video.getId(),
                video.getVideoUrl(),
                "newtube-videos",
                video.getUserId(),
                LocalDateTime.now()
        );
        kafkaService.pushToVideoEncoderQueue(request);
//        Push to kafka
        System.out.println("Video Entity");
        System.out.println(video);

        VideoDto completedResponse = new VideoDto(
                videoId,
                video.getFileName(),
                video.getFileSize(),
                video.getMimeType(),
                video.getTitle(),
                video.getDescription(),
                video.getVisibility(),
                video.getUserId()
        );
        completedResponse.setTags(
                video.getTags()
                        .stream()
                        .map(Tag::getName)
                        .toList()
        );

        System.out.println(completedResponse);
        return completedResponse;
    }

    @PostMapping("/{videoId}/ready")
    public ResponseEntity<Boolean> markVideoReady(
            @PathVariable Long videoId,
            @RequestBody VideoUploadResult resultDto) {

        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new RuntimeException("Video not found with ID: " + videoId));

        video.setUploadStatus(resultDto.getStatus() != null ? resultDto.getStatus() : "COMPLETED");
        video.setVideoUrl(resultDto.getS3Key());
        video.setUpdatedAt(LocalDateTime.now());

        System.out.println("Video " + videoId + " marked " + resultDto.getStatus()
                + " for " + resultDto.getResolution() + "p");

        videoRepository.save(video);

        return ResponseEntity.ok(true);
    }

    @GetMapping("/{videoId}/status")
    public Map<String, String> getVideoStatus(@PathVariable("videoId") Long videoId) {
        System.out.println("videoId: " + videoId);
        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new RuntimeException("Video not found"));
        return Map.of("status", video.getUploadStatus());
    }

    @PostMapping("/resolution/initiate")
    public VideoResolution initiateVideoResolution(@RequestBody VideoResolutionDto resolution) {
        System.out.println(resolution);
        VideoResolution newResolution = new VideoResolution();
        newResolution.setVideoId(resolution.getVideoId());
        newResolution.setResolution(resolution.getResolution());
        newResolution.setStatus(VideoResolution.Status.PENDING);
        newResolution.setCreatedAt(LocalDateTime.now());

        return videoResolutionRepository.save(newResolution);
    }

    private int estimateBitrate(int resolution) {
        return switch (resolution) {
            case 144 -> 150_000;
            case 240 -> 300_000;
            case 360 -> 750_000;
            case 480 -> 1_250_000;
            case 720 -> 2_500_000;
            case 1080 -> 5_000_000;
            default -> 1_000_000;
        };
    }

    private String getResolutionDimensions(int res) {
        return switch (res) {
            case 1080 -> "1920x1080";
            case 720 -> "1280x720";
            case 480 -> "854x480";
            case 360 -> "640x360";
            default -> "1280x720";
        };
    }

    private String generateAndUploadMasterPlaylist(Long videoId) {

        List<VideoResolution> resolutions =
                videoResolutionRepository.findByVideoId(videoId);

        StringBuilder playlist = new StringBuilder();
        playlist.append("#EXTM3U\n");
        playlist.append("#EXT-X-VERSION:3\n\n");

        for (VideoResolution r : resolutions) {
            playlist.append("#EXT-X-STREAM-INF:BANDWIDTH=")
                    .append(estimateBitrate(r.getResolution()))
                    .append(",RESOLUTION=")
                    .append(getResolutionDimensions(r.getResolution()))
                    .append("\n")
                    // IMPORTANT: relative paths, no bucket, no leading slash
                    .append(String.format("%dp/master.m3u8\n\n", r.getResolution()));
        }

        String playlistKey = String.format("videos/%d/hls/master.m3u8", videoId);

        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket("newtube-videos")
                        .key(playlistKey)
                        .contentType("application/x-mpegURL")
                        .build(),
                software.amazon.awssdk.core.sync.RequestBody.fromString(playlist.toString())
        );

        return playlistKey;
    }

    @GetMapping("/{videoId}")
    public WatchVideoDto getWatchData(@PathVariable Long videoId) {

        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new ResourceNotFoundException("Video not found"));

        if (!"READY".equals(video.getUploadStatus())) {
            throw new IllegalStateException("Video is not ready for playback");
        }

        String cloudFrontBaseUrl = "https://d3bf5hxirreilw.cloudfront.net";
        String hlsMasterUrl =
                cloudFrontBaseUrl + "/videos/" + video.getId() + "/hls/master.m3u8";

        List<Integer> resolutions =
                videoResolutionRepository
                        .findByVideoIdAndStatusOrderByResolutionDesc(
                                videoId,
                                VideoResolution.Status.DONE
                        )
                        .stream()
                        .map(VideoResolution::getResolution)
                        .toList();

        System.out.println(resolutions);

        WatchVideoDto response = new WatchVideoDto();
        response.setVideoId(video.getId());
        response.setTitle(video.getTitle());
        response.setDescription(video.getDescription());
        response.setHlsUrl(hlsMasterUrl);

        response.setChannelName(video.getChannelName()); // temp
        response.setChannelPictureUrl(video.getChannelPictureUrl());

        response.setViewCount(video.getViewCount());
        response.setUploadedAt(video.getUploadedAt());

        response.setAvailableResolutions(resolutions);
        response.setDefaultQuality("AUTO");

        return response;
    }


    @Transactional
    @PostMapping("/resolution/save")
    public ResponseEntity<VideoResolution> saveVideoResolution(@RequestBody VideoResolution resolution) {

        // 1) Fetch the DB entity
        VideoResolution vr = videoResolutionRepository
                .findByVideoIdAndResolution(resolution.getVideoId(), resolution.getResolution())
                .orElseThrow(() -> new RuntimeException("Resolution not found for video"));

        // 2) Update fields
        if (resolution.getOutputUrl() != null) {
            vr.setOutputUrl(resolution.getOutputUrl());
        }

        vr.setStatus(VideoResolution.Status.DONE);
        vr.setUpdatedAt(LocalDateTime.now());
        videoResolutionRepository.saveAndFlush(vr);

        // 3) Check pending resolutions for this video
        boolean hasPending = videoResolutionRepository
                .existsByVideoIdAndStatus(resolution.getVideoId(), VideoResolution.Status.PENDING);

        System.out.println("PENDING ONES: ");
        System.out.println(hasPending);

        if (!hasPending) {
            System.out.println("All resolutions completed for video " + resolution.getVideoId());

            String masterKey = generateAndUploadMasterPlaylist(resolution.getVideoId());

            Video video = videoRepository.findById(resolution.getVideoId())
                    .orElseThrow(() -> new RuntimeException("Video not found"));

            video.setVideoUrl(masterKey);
            video.setUploadStatus("READY");
            video.setUpdatedAt(LocalDateTime.now());
            videoRepository.save(video);

            System.out.println("Master playlist uploaded: " + masterKey);
        }


        return ResponseEntity.ok(vr);
    }

    @PostMapping("/{videoId}/view")
    public ResponseEntity<Void> incrementView(@PathVariable Long videoId) {

        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new RuntimeException("Video not found"));

        video.setViewCount(video.getViewCount() + 1);
        videoRepository.save(video);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{videoId}/thumbnail")
    public ResponseEntity<?> uploadThumbnail(
            @PathVariable Long videoId,
            @RequestParam("thumbnail") MultipartFile file
    ) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("Thumbnail file is required");
        }

        if (file.getContentType() == null || !file.getContentType().startsWith("image/")) {
            return ResponseEntity.badRequest().body("Only image files are allowed");
        }

        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new RuntimeException("Video not found"));

        try {
            String extension = "";

            String original = file.getOriginalFilename();
            if (original != null && original.contains(".")) {
                extension = original.substring(original.lastIndexOf("."));
            }

            // S3 key (YouTube-like structure)
            String s3Key = String.format(
                    "videos/%d/thumbnail/%d%s",
                    videoId,
                    System.currentTimeMillis(),
                    extension
            );

            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket("newtube-videos")
                            .key(s3Key)
                            .contentType(file.getContentType())
                            .cacheControl("public, max-age=31536000")
                            .build(),
                    software.amazon.awssdk.core.sync.RequestBody.fromBytes(file.getBytes())
            );

            // CloudFront URL
            String thumbnailUrl =
                    "https://d3bf5hxirreilw.cloudfront.net/" + s3Key;

            video.setThumbnailUrl(thumbnailUrl);
            video.setUpdatedAt(LocalDateTime.now());
            videoRepository.save(video);

            return ResponseEntity
                    .status(HttpStatus.CREATED)
                    .body(Map.of("thumbnailUrl", thumbnailUrl));

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Failed to upload thumbnail");
        }
    }

    @GetMapping
    public List<GetVideoDto> getVideos(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(required = false) Long userId
    ) {

        List<String> normalizedTags = tags == null
                ? null
                : tags.stream()
                .map(this::normalizeTag)
                .filter(t -> !t.isBlank())
                .toList();

        List<Video> videos =
                videoRepository.searchVideos(q, normalizedTags, userId);

        return videos.stream()
                .map(video -> {
                    GetVideoDto dto = new GetVideoDto();
                    dto.setId(video.getId());
                    dto.setVideoTitle(video.getTitle());
                    dto.setThumbnailUrl(video.getThumbnailUrl());
                    dto.setViewCount(video.getViewCount());
                    dto.setUploadedAt(video.getUploadedAt());
                    dto.setUserId(video.getUserId());
                    dto.setChannelName(video.getChannelName());
                    dto.setChannelPictureUrl(video.getChannelPictureUrl());
                    return dto;
                })
                .toList();
    }

    @GetMapping("/tags")
    public List<TagDto> getRecommendedTags(
            @RequestParam(defaultValue = "20") int limit
    ) {

        return tagRepository
                .findTop20ByOrderByUsageCountDesc()
                .stream()
                .limit(limit)
                .map(tag -> new TagDto(
                        tag.getName(),
                        tag.getUsageCount()
                ))
                .toList();
    }

    @GetMapping("/suggestions")
    public List<VideoSuggestionDto> suggestions(
            @RequestParam("q") String query
    ) {
        return videoRepository.findTop10ByTitleContainingIgnoreCase(query)
                .stream()
                .map(video -> new VideoSuggestionDto(video.getId(), video.getTitle()))
                .toList();
    }

    @GetMapping("/test")
    public String testEndpoint() {
        return "Video service is running!";
    }
}
