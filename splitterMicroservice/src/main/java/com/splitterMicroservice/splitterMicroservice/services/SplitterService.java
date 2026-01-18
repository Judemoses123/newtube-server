package com.splitterMicroservice.splitterMicroservice.services;

import com.splitterMicroservice.splitterMicroservice.client.VideoClient;
import com.splitterMicroservice.splitterMicroservice.dto.VideoResolutionDto;
import com.splitterMicroservice.splitterMicroservice.dto.VideoUploadResult;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.nio.file.*;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

@Service
public class SplitterService {

    private final S3Client s3Client;
    private final VideoClient videoClient;

    public SplitterService(S3Client s3Client, VideoClient videoClient) {
        this.s3Client = s3Client;
        this.videoClient = videoClient;
    }

    /* ---------------------------------------------------
       DOWNLOAD SOURCE
    --------------------------------------------------- */

    private Path downloadSource(String s3Key, Long videoId) throws IOException {
        Path dir = Paths.get(System.getProperty("java.io.tmpdir"), "splitter", "src");
        Files.createDirectories(dir);

        Path file = dir.resolve("input_" + videoId + ".mp4");

        s3Client.getObject(
                GetObjectRequest.builder()
                        .bucket("newtube-videos")
                        .key(s3Key)
                        .build(),
                ResponseTransformer.toFile(file)
        );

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

    private void uploadHls(Path dir, Long videoId, int res) throws IOException {
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
            for (Path f : files) {
                if (!Files.isRegularFile(f)) continue;

                String key = String.format(
                        "videos/%d/hls/%dp/%s",
                        videoId, res, f.getFileName()
                );

                s3Client.putObject(
                        PutObjectRequest.builder()
                                .bucket("newtube-videos")
                                .key(key)
                                .contentType(mime(f))
                                .build(),
                        f
                );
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

        List<VideoResolutionDto> resolutions =
                videoClient.getAllResolutions(videoId);

        StringBuilder m3u8 = new StringBuilder();
        m3u8.append("#EXTM3U\n#EXT-X-VERSION:3\n\n");

        for (VideoResolutionDto r : resolutions) {
            m3u8.append(String.format(
                    "#EXT-X-STREAM-INF:BANDWIDTH=%d,RESOLUTION=%s\n",
                    bandwidth(r.getResolution()),
                    dimensions(r.getResolution())
            ));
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
            src = downloadSource(sourceKey, videoId);

            out = Paths.get(
                    System.getProperty("java.io.tmpdir"),
                    "splitter", "hls", videoId.toString(), resolution + "p"
            );
            Files.createDirectories(out);

            Path playlist = out.resolve("master.m3u8");
            String segments = out.resolve("segment_%03d.ts").toString();

            Process p = new ProcessBuilder(
                    "ffmpeg",
                    "-y",
                    "-i", src.toString(),
                    "-c:v", "copy",
                    "-c:a", "copy",
                    "-hls_time", "10",
                    "-hls_list_size", "0",
                    "-hls_segment_filename", segments,
                    playlist.toString()
            ).inheritIO().start();

            if (p.waitFor() != 0)
                throw new RuntimeException("FFmpeg failed");

            uploadHls(out, videoId, resolution);

            VideoResolutionDto dto = new VideoResolutionDto();
            dto.setVideoId(videoId);
            dto.setResolution(resolution);
            dto.setOutputUrl(
                    String.format("videos/%d/hls/%dp/master.m3u8", videoId, resolution)
            );

            videoClient.saveVideoResolution(dto);

        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            cleanup(out);
            cleanup(src);
        }
    }

    /* ---------------------------------------------------
       FINALIZE VIDEO
    --------------------------------------------------- */

    public void finalizeVideo(Long videoId) {
        try {
            Path master = generateMaster(videoId);

            String key = String.format("videos/%d/hls/master.m3u8", videoId);

            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket("newtube-videos")
                            .key(key)
                            .contentType("application/x-mpegURL")
                            .build(),
                    master
            );

            VideoUploadResult result = VideoUploadResult.builder()
                    .videoId(videoId)
                    .s3Key(key)
                    .status("COMPLETED")
                    .build();

            videoClient.markVideoReady(videoId, result);

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /* ---------------------------------------------------
       CLEANUP
    --------------------------------------------------- */

    private void cleanup(Path p) {
        if (p == null || !Files.exists(p)) return;
        try (Stream<Path> s = Files.walk(p)) {
            s.sorted(Comparator.reverseOrder())
                    .forEach(x -> {
                        try { Files.deleteIfExists(x); } catch (IOException ignored) {}
                    });
        } catch (IOException ignored) {}
    }
}
