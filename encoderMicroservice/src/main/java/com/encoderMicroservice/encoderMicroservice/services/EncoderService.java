package com.encoderMicroservice.encoderMicroservice.services;

import com.encoderMicroservice.encoderMicroservice.client.VideoClient;
import com.encoderMicroservice.encoderMicroservice.dto.VideoDurationUpdate;
import com.encoderMicroservice.encoderMicroservice.dto.VideoProgressUpdate;
import com.encoderMicroservice.encoderMicroservice.dto.VideoSplitRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
public class EncoderService {

    private static final Logger log = LoggerFactory.getLogger(EncoderService.class);

    private final ObjectMapper objectMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final S3Client s3Client;
    private final VideoClient videoClient;
    private final String bucketName;

    public EncoderService(
            ObjectMapper objectMapper,
            KafkaTemplate<String, String> kafkaTemplate,
            S3Client s3Client,
            VideoClient videoClient,
            @org.springframework.beans.factory.annotation.Value("${AWS_S3_BUCKET:newtube-videos}") String bucketName
    ) {
        this.objectMapper = objectMapper;
        this.kafkaTemplate = kafkaTemplate;
        this.s3Client = s3Client;
        this.videoClient = videoClient;
        this.bucketName = bucketName;
    }

    // Changed from private to public so Spring AOP @Retryable proxy can intercept
    @Retryable(value = {S3Exception.class, FeignException.class}, maxAttempts = 5, backoff = @Backoff(delay = 1000, multiplier = 2))
    public String downloadFile(String s3Key, Long videoId) {
        try {
            Path tempDir = Files.createTempDirectory("enc_dl_" + videoId);
            Path localPath = tempDir.resolve("input.mp4");

            s3Client.getObject(
                    GetObjectRequest.builder().bucket(bucketName).key(s3Key).build(),
                    ResponseTransformer.toFile(localPath)
            );

            return localPath.toString();

        } catch (IOException e) {
            throw new RuntimeException("Download failed", e);
        }
    }

    private Map<String, String> extractMetadata(String videoPath) {
        Map<String, String> meta = new HashMap<>();
        try {
            Process p = new ProcessBuilder("ffprobe", "-v", "error", "-select_streams", "v:0",
                    "-show_entries", "stream=width,height,duration",
                    "-of", "default=nw=1:nk=1", videoPath).start();

            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                meta.put("width", r.readLine().trim());
                meta.put("height", r.readLine().trim());
                meta.put("duration", r.readLine().trim());
            }

            // Drain stderr
            try (BufferedReader err = new BufferedReader(new InputStreamReader(p.getErrorStream()))) {
                String errLine;
                while ((errLine = err.readLine()) != null) {
                    log.warn("[ffprobe ERR] {}", errLine);
                }
            }

            if (p.waitFor() != 0) throw new RuntimeException("ffprobe error");

            return meta;

        } catch (Exception e) {
            throw new RuntimeException("Metadata extraction failed", e);
        }
    }

    private Path encodeToMp4(String inputPath, int resolution, Long videoId) {
        try {
            Path tempDir = Files.createTempDirectory("enc_out_" + videoId + "_" + resolution);
            Path outputPath = tempDir.resolve(resolution + "p.mp4");

            ProcessBuilder pb = new ProcessBuilder(
                    "ffmpeg", "-y", "-i", inputPath,
                    "-vf", "scale=-2:" + resolution,
                    "-c:v", "libx264", "-preset", "ultrafast", "-crf", "25",
                    "-c:a", "aac", "-b:a", "96k",
                    "-threads", "0",
                    outputPath.toString()
            );
            Process p = pb.start();

            // Drain stdout async
            Thread outDrain = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    while (r.readLine() != null) {
                    }
                } catch (IOException ignored) {
                }
            });
            outDrain.start();

            // Drain stderr and log errors
            StringBuilder errLog = new StringBuilder();
            try (BufferedReader err = new BufferedReader(new InputStreamReader(p.getErrorStream()))) {
                String line;
                while ((line = err.readLine()) != null) {
                    errLog.append(line).append("\n");
                }
            }

            int exit = p.waitFor();
            outDrain.join();

            if (exit != 0) {
                log.error("[FFmpeg ERR {}p] {}", resolution, errLog);
                throw new RuntimeException("FFmpeg failed (code " + exit + ")");
            }

            if (!Files.exists(outputPath) || Files.size(outputPath) == 0) {
                throw new RuntimeException("Output file invalid");
            }

            return outputPath;

        } catch (Exception e) {
            throw new RuntimeException("Encoding failed for " + resolution + "p", e);
        }
    }

    // Changed from private to public so Spring AOP @Retryable proxy can intercept
    @Retryable(value = {S3Exception.class, FeignException.class}, maxAttempts = 5, backoff = @Backoff(delay = 1000, multiplier = 2))
    public String uploadToS3(Path localPath, Long videoId, int resolution) {
        String key = String.format("videos/%d/encoded/%dp/output.mp4", videoId, resolution);

        try {
            s3Client.putObject(
                    PutObjectRequest.builder().bucket(bucketName).key(key).contentType("video/mp4").build(),
                    RequestBody.fromFile(localPath)
            );
            return key;

        } catch (Exception e) {
            throw new RuntimeException("S3 upload failed", e);
        }
    }

    // Changed from private to public so Spring AOP @Retryable proxy can intercept
    @Retryable(value = {Exception.class}, maxAttempts = 5, backoff = @Backoff(delay = 1000, multiplier = 2))
    public void pushToKafka(String s3Key, Long videoId, int resolution) {
        try {
            VideoSplitRequest req = new VideoSplitRequest();
            req.setVideoId(videoId);
            req.setS3Key(s3Key);
            req.setBucketName(bucketName);
            req.setResolution(resolution);
            req.setCreatedAt(LocalDateTime.now());

            kafkaTemplate.send("video-split-topic", videoId.toString(), objectMapper.writeValueAsString(req));

        } catch (Exception e) {
            throw new RuntimeException("Kafka failed", e);
        }
    }

    private void safeUpdateProgress(Long videoId, int percentage) {
        try {
            videoClient.uploadProgressStatus(videoId, new VideoProgressUpdate(percentage));
        } catch (Exception e) {
            log.warn("Failed to set {}% progress for video {}: {}", percentage, videoId, e.getMessage());
        }
    }

    private void safeUpdateDuration(Long videoId, double durationSeconds) {
        try {
            VideoDurationUpdate videoDuration = new VideoDurationUpdate(durationSeconds);
            videoClient.updateVideoDuration(videoId, videoDuration);
            log.info("Sent duration {}s for video {}", durationSeconds, videoId);
        } catch (Exception e) {
            log.warn("Failed to set {} duration for video {}: {}", durationSeconds, videoId, e.getMessage());
        }
    }

    public Boolean processVideo(String s3Key, Long videoId) {
        safeUpdateProgress(videoId, 20);

        String inputStr = downloadFile(s3Key, videoId);
        Path inputPath = Paths.get(inputStr);
        Path inputDir = inputPath.getParent();

        Map<String, String> meta = extractMetadata(inputStr);
        if (meta == null || meta.get("height") == null) {
            cleanup(inputDir);
            return false;
        }

        try {
            double durationSeconds = Double.parseDouble(meta.get("duration"));
            safeUpdateDuration(videoId, durationSeconds);
        } catch (NumberFormatException e) {
            log.error("Invalid duration format for video {}: {}", videoId, meta.get("duration"));
        }

        int srcHeight = Integer.parseInt(meta.get("height").trim());
        List<Integer> resList = Arrays.stream(new int[]{1080, 720, 360})
                .filter(r -> r <= srcHeight)
                .boxed()
                .collect(Collectors.toList());

        try {
            videoClient.setTargetResolutionCount(videoId, resList.size());
        } catch (Exception e) {
            log.warn("Failed to set target resolution count for video {}: {}", videoId, e.getMessage());
        }

        AtomicInteger done = new AtomicInteger(0);
        AtomicInteger failed = new AtomicInteger(0);

        ExecutorService executor = Executors.newFixedThreadPool(resList.size());
        List<Future<Void>> futures = new ArrayList<>();

        for (int res : resList) {
            futures.add(executor.submit(() -> {
                String outputKey = String.format("videos/%d/encoded/%dp/output.mp4", videoId, res);
                try {
                    s3Client.headObject(HeadObjectRequest.builder().bucket(bucketName).key(outputKey).build());
                    log.info("Skipping {}p: Already exists", res);
                    done.incrementAndGet();
                    return null;
                } catch (NoSuchKeyException e) {
                    // Proceed to encode
                } catch (Exception e) {
                    throw new RuntimeException("S3 head check failed", e);
                }

                try {
                    Path encodedPath = encodeToMp4(inputStr, res, videoId);
                    Path outputDir = encodedPath.getParent();

                    String uploadKey = uploadToS3(encodedPath, videoId, res);
                    if (uploadKey != null) {
                        pushToKafka(uploadKey, videoId, res);
                    }

                    int count = done.incrementAndGet();
                    int prog = 20 + (int) (60.0 * count / resList.size());
                    safeUpdateProgress(videoId, prog);

                    cleanup(outputDir);

                } catch (Exception e) {
                    log.error("Failed resolution {}p for video {}: {}", res, videoId, e.getMessage());
                    failed.incrementAndGet();
                    safeUpdateProgress(videoId, 0);
                }
                return null;
            }));
        }

        for (Future<Void> f : futures) {
            try {
                f.get();
            } catch (Exception e) {
                log.error("Resolution processing failed: {}", e.getMessage());
            }
        }

        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.MINUTES)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }

        // Only report success if ALL resolutions succeeded (none failed)
        boolean allSucceeded = failed.get() == 0 && done.get() == resList.size();
        if (allSucceeded) {
            safeUpdateProgress(videoId, 80);
        } else {
            log.error("Video {} encoding partially failed: {}/{} succeeded", videoId, done.get(), resList.size());
        }

        cleanup(inputDir);
        return allSucceeded;
    }

    private void cleanupFile(Path path) {
        try {
            if (path != null) Files.deleteIfExists(path);
        } catch (IOException ignored) {
        }
    }

    private void cleanup(Path dir) {
        if (dir == null) return;
        try {
            Files.walk(dir)
                    .sorted(Comparator.reverseOrder())
                    .forEach(this::cleanupFile);
        } catch (IOException ignored) {
        }
    }
}
