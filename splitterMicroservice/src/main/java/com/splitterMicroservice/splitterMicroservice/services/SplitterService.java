package com.splitterMicroservice.splitterMicroservice.services;

import com.splitterMicroservice.splitterMicroservice.client.VideoClient;
import com.splitterMicroservice.splitterMicroservice.dto.VideoProgressUpdate;
import com.splitterMicroservice.splitterMicroservice.dto.VideoResolutionDto;
import com.splitterMicroservice.splitterMicroservice.dto.VideoUploadResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import feign.FeignException;
import java.util.stream.Stream;

    private void safeUpdateProgress(Long videoId, int percentage) {
        try {
            videoClient.uploadProgressStatus(videoId, new VideoProgressUpdate(percentage));
        } catch (Exception e) {
            log.warn("Failed to set {}% progress for video {}: {}", percentage, videoId, e.getMessage());
        }
    }

@Service
public class SplitterService {

    private static final Logger log = LoggerFactory.getLogger(SplitterService.class);

    private final VideoClient videoClient;
    private final String bucketName;

    public SplitterService(S3Client s3Client, 
                           VideoClient videoClient,
                           @org.springframework.beans.factory.annotation.Value("${AWS_S3_BUCKET:newtube-videos}") String bucketName) {
        this.s3Client = s3Client;
        this.videoClient = videoClient;
        this.bucketName = bucketName;
    }

    /* ---------------------------------------------------
       DOWNLOAD SOURCE
    --------------------------------------------------- */

    // Changed from private to public so Spring AOP @Retryable proxy can intercept
    @Retryable(value = {S3Exception.class, FeignException.class}, maxAttempts = 5, backoff = @Backoff(delay = 1000, multiplier = 2))
    public Path downloadSource(String s3Key, Long videoId) throws IOException {
        Path dir = Paths.get(System.getProperty("java.io.tmpdir"), "splitter", "src");
        Files.createDirectories(dir);

        Path file = dir.resolve("input_" + videoId + ".mp4");

        s3Client.getObject(GetObjectRequest.builder().bucket(bucketName).key(s3Key).build(), ResponseTransformer.toFile(file));

        return file;
    }

    /* ---------------------------------------------------
       MIME
    --------------------------------------------------- */

    private String mime(Path p) {
        String n = p.getFileName().toString();
        if (n.endsWith(".m3u8")) return "application/x-mpegURL";
        if (n.endsWith(".ts")) return "video/mp2t";
        return "application/octet-stream";
    }

    /* ---------------------------------------------------
       HLS UPLOAD
    --------------------------------------------------- */

    // Changed from private to public so Spring AOP @Retryable proxy can intercept
    @Retryable(value = {S3Exception.class, FeignException.class}, maxAttempts = 5, backoff = @Backoff(delay = 1000, multiplier = 2))
    public void uploadHls(Path dir, Long videoId, int res) throws IOException {
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
            for (Path f : files) {
                if (!Files.isRegularFile(f)) continue;

                String key = String.format("videos/%d/hls/%dp/%s", videoId, res, f.getFileName());

                s3Client.putObject(PutObjectRequest.builder().bucket(bucketName).key(key).contentType(mime(f)).build(), f);
            }
        }
    }

    /* ---------------------------------------------------
       MASTER PLAYLIST
    --------------------------------------------------- */

    private Path generateMaster(Long videoId) throws IOException {
        Path dir = Paths.get(System.getProperty("java.io.tmpdir"), "splitter", "master", videoId.toString());
        Files.createDirectories(dir);

        Path master = dir.resolve("master.m3u8");

        List<VideoResolutionDto> resolutions = videoClient.getAllResolutions(videoId);

        StringBuilder m3u8 = new StringBuilder();
        m3u8.append("#EXTM3U\n#EXT-X-VERSION:3\n\n");

        for (VideoResolutionDto r : resolutions) {
            m3u8.append(String.format("#EXT-X-STREAM-INF:BANDWIDTH=%d,RESOLUTION=%s\n", bandwidth(r.getResolution()), dimensions(r.getResolution())));
            m3u8.append(r.getResolution()).append("p/master.m3u8\n\n");
        }

        Files.writeString(master, m3u8.toString());
        return master;
    }

    private int bandwidth(int r) {
        return switch (r) {
            case 1080 -> 5_400_000;
            case 720 -> 3_500_000;
            case 480 -> 1_200_000;
            case 360 -> 800_000;
            default -> 1_000_000;
        };
    }

    private String dimensions(int r) {
        return switch (r) {
            case 1080 -> "1920x1080";
            case 720 -> "1280x720";
            case 480 -> "854x480";
            case 360 -> "640x360";
            default -> "1280x720";
        };
    }

    /* ---------------------------------------------------
       PROCESS ONE RESOLUTION
    --------------------------------------------------- */

    public void processResolution(String sourceKey, Long videoId, int resolution) {

        Path src = null;
        Path out = null;

        try {
            // Idempotency check
            String masterKey = String.format("videos/%d/hls/%dp/master.m3u8", videoId, resolution);
            try {
                s3Client.headObject(HeadObjectRequest.builder().bucket(bucketName).key(masterKey).build());
                log.info("Skipping {}p: Already exists", resolution);
                return;
            } catch (NoSuchKeyException e) {
                // Proceed
            } catch (Exception e) {
                throw new RuntimeException("S3 head check failed", e);
            }

            // === GUARANTEE THE ROW EXISTS BEFORE SAVING ===
            VideoResolutionDto initDto = new VideoResolutionDto();
            initDto.setVideoId(videoId);
            initDto.setResolution(resolution);
            videoClient.initiateVideoResolution(initDto);

            log.info("Starting HLS split for {}p (videoId={})", resolution, videoId);

            src = downloadSource(sourceKey, videoId);

            out = Paths.get(System.getProperty("java.io.tmpdir"), "splitter", "hls", videoId.toString(), resolution + "p");
            Files.createDirectories(out);

            Path playlist = out.resolve("master.m3u8");
            String segmentPattern = out.resolve("segment_%03d.ts").toString();

            Process p = new ProcessBuilder("ffmpeg", "-y", "-i", src.toString(), "-c:v", "copy", "-c:a", "copy", "-hls_time", "10", "-hls_list_size", "0", "-hls_segment_filename", segmentPattern, playlist.toString()).inheritIO().start();

            if (p.waitFor() != 0) {
                throw new RuntimeException("FFmpeg HLS split failed for " + resolution + "p");
            }

            uploadHls(out, videoId, resolution);

            // Now safely update
            VideoResolutionDto updateDto = new VideoResolutionDto();
            updateDto.setVideoId(videoId);
            updateDto.setResolution(resolution);
            updateDto.setOutputUrl(String.format("videos/%d/hls/%dp/master.m3u8", videoId, resolution));

            videoClient.saveVideoResolution(updateDto);

            log.info("{}p HLS completed", resolution);
            safeUpdateProgress(videoId, 90);

            videoClient.saveVideoResolution(updateDto);

            log.info("{}p HLS completed", resolution);
            safeUpdateProgress(videoId, 90);

        } catch (Exception e) {
            log.error("Failed to process {}p: {}", resolution, e.getMessage(), e);
            // Set FAILED status explicitly — previously this was saving with status DONE because
            // saveVideoResolution always set DONE regardless of outputUrl being null
            try {
                VideoResolutionDto failedDto = new VideoResolutionDto();
                failedDto.setVideoId(videoId);
                failedDto.setResolution(resolution);
                failedDto.setOutputUrl(null);
                failedDto.setStatus("FAILED");
                videoClient.saveVideoResolution(failedDto);
            } catch (Exception ex) {
                log.error("Failed to mark resolution {}p as FAILED: {}", resolution, ex.getMessage());
            }
            throw new RuntimeException("Resolution processing failed for " + resolution + "p", e);
        } finally {
            cleanup(out);
            cleanup(src);
        }
    }


    /* ---------------------------------------------------
       CLEANUP
    --------------------------------------------------- */

    private void cleanup(Path p) {
        if (p == null || !Files.exists(p)) return;
        try (Stream<Path> s = Files.walk(p)) {
            s.sorted(Comparator.reverseOrder()).forEach(x -> {
                try {
                    Files.deleteIfExists(x);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }
}
