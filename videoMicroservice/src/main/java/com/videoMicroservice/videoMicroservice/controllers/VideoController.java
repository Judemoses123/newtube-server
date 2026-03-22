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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("")
public class VideoController {

    private static final Logger log = LoggerFactory.getLogger(VideoController.class);

    private final VideoRepository videoRepository;
    private final VideoResolutionRepository videoResolutionRepository;
    private final TagRepository tagRepository;
    private final KafkaService kafkaService;
    private final S3Client s3Client;
    private final String bucketName;
    private final String cloudFrontUrl;

    public VideoController(VideoRepository videoRepository,
                           KafkaService kafkaService,
                           VideoResolutionRepository videoResolutionRepository,
                           S3Client s3Client,
                           TagRepository tagRepository,
                           @org.springframework.beans.factory.annotation.Value("${AWS_S3_BUCKET:newtube-videos}") String bucketName,
                           @org.springframework.beans.factory.annotation.Value("${CLOUDFRONT_URL:https://d3bf5hxirreilw.cloudfront.net}") String cloudFrontUrl) {
        this.videoRepository = videoRepository;
        this.kafkaService = kafkaService;
        this.videoResolutionRepository = videoResolutionRepository;
        this.s3Client = s3Client;
        this.tagRepository = tagRepository;
        this.bucketName = bucketName;
        this.cloudFrontUrl = cloudFrontUrl;
    }

    private String normalizeTag(String raw) {
        return raw.trim().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    @Transactional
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

                Tag tag = tagRepository.findByName(normalized).orElseGet(() -> {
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

        response.setTags(saved.getTags().stream().map(Tag::getName).toList());

        return response;

    }

    @PostMapping("/{videoId}/duration")
    public ResponseEntity<Void> updateVideoDuration(
            @PathVariable Long videoId,
            @RequestBody VideoDurationUpdate update
    ) {
        Video video = videoRepository.findById(videoId)
                .orElseThrow(() -> new RuntimeException("Video not found: " + videoId));

        video.setVideoDuration(update.getVideoDuration());  // add duration field to entity if missing
        video.setUpdatedAt(LocalDateTime.now());
        videoRepository.save(video);

        log.info("Updated duration for video {}: {}s", videoId, update.getVideoDuration());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{videoId}/target-count")
    public void setTargetResolutionCount(@PathVariable Long videoId, @RequestBody Integer count) {
        Video video = videoRepository.findById(videoId).orElseThrow(() -> new RuntimeException("Video not found"));
        video.setTargetResolutionCount(count);
        videoRepository.save(video);
        log.info("Set target resolution count for video {}: {}", videoId, count);
    }

    @PostMapping("/{videoId}/complete")
    public VideoDto completeVideo(@PathVariable Long videoId, @RequestBody String key) {
        Video video = videoRepository.findById(videoId).orElseThrow(() -> new RuntimeException("Video not found with ID: " + videoId));

        video.setUploadStatus("UPLOADING");
        video.setVideoUrl(key);
        video.setProcessedResolutionCount(0); // reset if retry
        videoRepository.save(video);
        try {
            VideoEncodingRequest request = new VideoEncodingRequest(video.getId(), video.getVideoUrl(), bucketName, video.getUserId(), LocalDateTime.now());
            kafkaService.pushToVideoEncoderQueue(request);
            log.info("Video {} pushed to encoding pipeline", video.getId());
        } catch (Exception e) {
            log.error("Failed to push to Kafka for video {}. Marking FAILED.", video.getId(), e);
            video.setUploadStatus("FAILED");
            videoRepository.save(video);
            throw new RuntimeException("Failed to queue video for encoding", e);
        }

        VideoDto completedResponse = new VideoDto(videoId, video.getFileName(), video.getFileSize(), video.getMimeType(), video.getTitle(), video.getDescription(), video.getVisibility(), video.getUserId());
        completedResponse.setTags(video.getTags().stream().map(Tag::getName).toList());

        return completedResponse;
    }

    @PostMapping("/{videoId}/ready")
    public ResponseEntity<Boolean> markVideoReady(@PathVariable Long videoId, @RequestBody VideoUploadResult resultDto) {

        Video video = videoRepository.findById(videoId).orElseThrow(() -> new RuntimeException("Video not found with ID: " + videoId));

        video.setUploadStatus("READY");
        video.setVideoUrl(resultDto.getS3Key());
        video.setUpdatedAt(LocalDateTime.now());

        log.info("Video {} marked READY (s3Key={})", videoId, resultDto.getS3Key());

        videoRepository.save(video);

        return ResponseEntity.ok(true);
    }

    @PostMapping("/{videoId}/failed")
    public ResponseEntity<Boolean> markVideoFailed(@PathVariable Long videoId) {
        Video video = videoRepository.findById(videoId).orElseThrow(() -> new RuntimeException("Video not found"));
        video.setUploadStatus("FAILED");
        video.setUpdatedAt(LocalDateTime.now());
        videoRepository.save(video);
        log.warn("Video {} marked as FAILED by processing pipeline", videoId);
        return ResponseEntity.ok(true);
    }

    @GetMapping("/{videoId}/status")
    public Map<String, ?> getVideoStatus(@PathVariable("videoId") Long videoId) {
        Video video = videoRepository.findById(videoId).orElseThrow(() -> new RuntimeException("Video not found"));
        return Map.of("status", video.getUploadStatus() != null ? video.getUploadStatus() : "UNKNOWN", "uploadPercentage", video.getUploadPercentage() != null ? video.getUploadPercentage() : 0);
    }

    @PostMapping("/{videoId}/status")
    public void uploadProgressStatus(@PathVariable("videoId") Long videoId, @RequestBody VideoProgressUpdate request) {
        Integer newPercentage = request.getUploadPercentage();

        Video video = videoRepository.findById(videoId).orElseThrow(() -> new RuntimeException("Video not found"));

        int current = video.getUploadPercentage() != null ? video.getUploadPercentage() : 0;
        int finalPercentage = Math.max(current, newPercentage);   // Never go backwards

        video.setUploadPercentage(finalPercentage);
        videoRepository.save(video);

        log.info("Progress updated for video {}: {}%", videoId, finalPercentage);
    }

    @PostMapping("/resolution/initiate")
    public void initiateVideoResolution(@RequestBody VideoResolutionDto dto) {
        videoResolutionRepository.findByVideoIdAndResolution(dto.getVideoId(), dto.getResolution()).orElseGet(() -> {
            VideoResolution vr = new VideoResolution();
            vr.setVideoId(dto.getVideoId());
            vr.setResolution(dto.getResolution());
            vr.setStatus(VideoResolution.Status.PENDING);
            vr.setCreatedAt(LocalDateTime.now());
            return videoResolutionRepository.save(vr);
        });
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

        List<VideoResolution> resolutions = videoResolutionRepository.findByVideoId(videoId);

        StringBuilder playlist = new StringBuilder();
        playlist.append("#EXTM3U\n");
        playlist.append("#EXT-X-VERSION:3\n\n");

        for (VideoResolution r : resolutions) {
            playlist.append("#EXT-X-STREAM-INF:BANDWIDTH=").append(estimateBitrate(r.getResolution())).append(",RESOLUTION=").append(getResolutionDimensions(r.getResolution())).append("\n")
                    // IMPORTANT: relative paths, no bucket, no leading slash
                    .append(String.format("%dp/master.m3u8\n\n", r.getResolution()));
        }

        String playlistKey = String.format("videos/%d/hls/master.m3u8", videoId);

        s3Client.putObject(PutObjectRequest.builder().bucket(bucketName).key(playlistKey).contentType("application/x-mpegURL").build(), software.amazon.awssdk.core.sync.RequestBody.fromString(playlist.toString()));

        return playlistKey;
    }

    @GetMapping("/{videoId}")
    public WatchVideoDto getWatchData(@PathVariable Long videoId) {

        Video video = videoRepository.findById(videoId).orElseThrow(() -> new ResourceNotFoundException("Video not found"));

        if (!"READY".equals(video.getUploadStatus())) {
            throw new IllegalStateException("Video is not ready for playback");
        }

        String hlsMasterUrl = cloudFrontUrl + "/videos/" + video.getId() + "/hls/master.m3u8";

        List<Integer> resolutions = videoResolutionRepository.findByVideoIdAndStatusOrderByResolutionDesc(videoId, VideoResolution.Status.DONE).stream().map(VideoResolution::getResolution).toList();

        log.debug("Available resolutions for video {}: {}", videoId, resolutions);

        WatchVideoDto response = new WatchVideoDto();
        response.setVideoId(video.getId());
        response.setTitle(video.getTitle());
        response.setDescription(video.getDescription());
        response.setVisibility(video.getVisibility());
        response.setHlsUrl(hlsMasterUrl);

        response.setUserId(video.getUserId());
        response.setChannelName(video.getChannelName());
        response.setChannelPictureUrl(video.getChannelPictureUrl());

        response.setViewCount(video.getViewCount());
        response.setVideoDuration(video.getVideoDuration());
        response.setUploadedAt(video.getUploadedAt());

        response.setAvailableResolutions(resolutions);
        response.setDefaultQuality("AUTO");

        return response;
    }


    @Transactional
    @PostMapping("/resolution/save")
    public ResponseEntity<VideoResolution> saveVideoResolution(@RequestBody VideoResolutionDto dto) {

        VideoResolution vr = videoResolutionRepository.findByVideoIdAndResolution(dto.getVideoId(), dto.getResolution()).orElseGet(() -> {
            VideoResolution newVr = new VideoResolution();
            newVr.setVideoId(dto.getVideoId());
            newVr.setResolution(dto.getResolution());
            newVr.setStatus(VideoResolution.Status.PENDING);
            newVr.setCreatedAt(LocalDateTime.now());
            newVr.setUpdatedAt(LocalDateTime.now());
            return newVr;
        });

        VideoResolution.Status previousStatus = vr.getStatus();

        if (dto.getOutputUrl() != null) {
            vr.setOutputUrl(dto.getOutputUrl());
            vr.setStatus(VideoResolution.Status.DONE);
        } else if ("FAILED".equals(dto.getStatus())) {
            vr.setStatus(VideoResolution.Status.FAILED);
        }

        if (vr.getStatus() == null) {
            vr.setStatus(VideoResolution.Status.PENDING);
        }

        vr.setUpdatedAt(LocalDateTime.now());

        boolean wasNonTerminal = previousStatus == null
                || previousStatus == VideoResolution.Status.PENDING
                || previousStatus == VideoResolution.Status.PROCESSING;
        boolean nowTerminal = vr.getStatus() == VideoResolution.Status.DONE
                || vr.getStatus() == VideoResolution.Status.FAILED;
        boolean shouldBumpProcessedCount = wasNonTerminal && nowTerminal;

        videoResolutionRepository.saveAndFlush(vr);

        Video video = videoRepository.findById(dto.getVideoId()).orElseThrow(() -> new RuntimeException("Video not found"));

        int nextCount;
        if (shouldBumpProcessedCount) {
            int currentCount = video.getProcessedResolutionCount() != null ? video.getProcessedResolutionCount() : 0;
            nextCount = currentCount + 1;
            video.setProcessedResolutionCount(nextCount);
            videoRepository.save(video);
            log.info("Processed resolution {}/{} for video {}", nextCount, video.getTargetResolutionCount(), video.getId());
        } else {
            nextCount = video.getProcessedResolutionCount() != null ? video.getProcessedResolutionCount() : 0;
            log.debug("Resolution save for video {} ({}p): no pipeline count bump (idempotent or still non-terminal), count={}",
                    dto.getVideoId(), dto.getResolution(), nextCount);
        }

        // Finalize if all processed AND at least one successfully uploaded
        if (shouldBumpProcessedCount && video.getTargetResolutionCount() > 0 && nextCount >= video.getTargetResolutionCount()) {
            
            // Check if ANY resolutions succeeded
            boolean anySucceeded = videoResolutionRepository.existsByVideoIdAndStatus(video.getId(), VideoResolution.Status.DONE);
            
            if (anySucceeded) {
                log.info("All resolutions processed for video {}. Attempting finalize.", video.getId());
                String masterKey = generateAndUploadMasterPlaylist(video.getId());
                video.setVideoUrl(masterKey);
                video.setUploadStatus("READY");
                video.setUpdatedAt(LocalDateTime.now());
                videoRepository.save(video);
                log.info("Video {} is now READY with master playlist: {}", video.getId(), masterKey);
            } else {
                log.error("All resolutions processed for video {} but ALL FAILED.", video.getId());
                video.setUploadStatus("FAILED");
                videoRepository.save(video);
            }
        }

        return ResponseEntity.ok(vr);
    }

    @GetMapping("/resolutions")
    public List<VideoResolutionDto> getAllResolutions(@RequestParam Long videoId) {
        return videoResolutionRepository.findByVideoId(videoId).stream().map(vr -> {
            VideoResolutionDto dto = new VideoResolutionDto();
            dto.setVideoId(vr.getVideoId());
            dto.setResolution(vr.getResolution());
            dto.setStatus(vr.getStatus().toString());
            dto.setOutputUrl(vr.getOutputUrl());
            return dto;
        }).toList();
    }

    @PostMapping("/{videoId}/view")
    public ResponseEntity<Void> incrementView(@PathVariable Long videoId) {
        videoRepository.incrementViewCount(videoId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{videoId}/thumbnail")
    public ResponseEntity<?> uploadThumbnail(@PathVariable Long videoId, @RequestParam("thumbnail") MultipartFile file) {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("Thumbnail file is required");
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            return ResponseEntity.badRequest().body("Only image files are allowed");
        }

        Video video = videoRepository.findById(videoId).orElseThrow(() -> new RuntimeException("Video not found"));

        try {
            String extension = "";

            String original = file.getOriginalFilename();
            if (original != null && original.contains(".")) {
                extension = original.substring(original.lastIndexOf("."));
            }

            // S3 key (YouTube-like structure)
            String s3Key = String.format("videos/%d/thumbnail/%d%s", videoId, System.currentTimeMillis(), extension);

            s3Client.putObject(PutObjectRequest.builder().bucket(bucketName).key(s3Key).contentType(file.getContentType()).cacheControl("public, max-age=31536000").build(), software.amazon.awssdk.core.sync.RequestBody.fromBytes(file.getBytes()));

            // CloudFront URL
            String thumbnailUrl = cloudFrontUrl + "/" + s3Key;

            video.setThumbnailUrl(thumbnailUrl);
            video.setUpdatedAt(LocalDateTime.now());
            videoRepository.save(video);

            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("thumbnailUrl", thumbnailUrl));

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to upload thumbnail");
        }
    }

    @GetMapping
    public List<GetVideoDto> getVideos(@RequestParam(required = false) String q, @RequestParam(required = false) List<String> tags, @RequestParam(required = false) Long userId) {

        List<String> normalizedTags = tags == null ? null : tags.stream().map(this::normalizeTag).filter(t -> !t.isBlank()).toList();

        List<Video> videos = videoRepository.searchVideos(q, normalizedTags, userId);

        return videos.stream().map(video -> {
            GetVideoDto dto = new GetVideoDto();
            dto.setId(video.getId());
            dto.setVideoTitle(video.getTitle());
            dto.setThumbnailUrl(video.getThumbnailUrl());
            dto.setViewCount(video.getViewCount());
            dto.setVideoDuration(video.getVideoDuration());
            dto.setUploadedAt(video.getUploadedAt());
            dto.setUserId(video.getUserId());
            dto.setChannelName(video.getChannelName());
            dto.setChannelPictureUrl(video.getChannelPictureUrl());
            return dto;
        }).toList();
    }

    @GetMapping("/tags")
    public List<TagDto> getRecommendedTags(@RequestParam(defaultValue = "20") int limit) {

        return tagRepository.findTop20ByOrderByUsageCountDesc().stream().limit(limit).map(tag -> new TagDto(tag.getName(), tag.getUsageCount())).toList();
    }

    @GetMapping("/suggestions")
    public List<VideoSuggestionDto> suggestions(@RequestParam("q") String query) {
        return videoRepository.findTop10ByTitleContainingIgnoreCase(query).stream().map(video -> new VideoSuggestionDto(video.getId(), video.getTitle())).toList();
    }

    @GetMapping("/test")
    public String testEndpoint() {
        return "Video service is running!";
    }
}