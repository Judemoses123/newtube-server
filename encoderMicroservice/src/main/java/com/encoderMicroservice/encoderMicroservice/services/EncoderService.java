package com.encoderMicroservice.encoderMicroservice.services;

import com.encoderMicroservice.encoderMicroservice.client.VideoClient;
import com.encoderMicroservice.encoderMicroservice.dto.VideoProgressUpdate;
import com.encoderMicroservice.encoderMicroservice.dto.VideoSplitRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
public class EncoderService {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final S3Client s3Client;
    private final VideoClient videoClient;

    public EncoderService(
            ObjectMapper objectMapper,
            KafkaTemplate<String, String> kafkaTemplate,
            S3Client s3Client,
            VideoClient videoClient
    ) {
        this.objectMapper = objectMapper;
        this.kafkaTemplate = kafkaTemplate;
        this.s3Client = s3Client;
        this.videoClient = videoClient;
    }

    private String downloadFile(String s3Key, Long videoId) {
        try {
            Path tempDir = Files.createTempDirectory("enc_dl_" + videoId);
            Path localPath = tempDir.resolve("input.mp4");

            s3Client.getObject(
                    GetObjectRequest.builder().bucket("newtube-videos").key(s3Key).build(),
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

            // Add error drain
            try (BufferedReader err = new BufferedReader(new InputStreamReader(p.getErrorStream()))) {
                String errLine;
                while ((errLine = err.readLine()) != null) {
                    System.err.println("[ffprobe ERR] " + errLine);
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
                    "-c:v", "libx264", "-preset", "ultrafast", "-crf", "25",  // Faster preset, higher CRF for speed/lower quality trade-off
                    "-c:a", "aac", "-b:a", "96k",  // Lower audio bitrate
                    "-threads", "1",  // Limit to 1 thread to avoid CPU overload
                    outputPath.toString()
            );
            Process p = pb.start();

            // Drain stdout async
            Thread outDrain = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    while (r.readLine() != null) {}
                } catch (IOException ignored) {}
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
                System.err.println("[FFmpeg ERR " + resolution + "p] " + errLog.toString());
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

    private String uploadToS3(Path localPath, Long videoId, int resolution) {
        String key = String.format("videos/%d/encoded/%dp/output.mp4", videoId, resolution);

        try {
            s3Client.putObject(
                    PutObjectRequest.builder().bucket("newtube-videos").key(key).contentType("video/mp4").build(),
                    RequestBody.fromFile(localPath)
            );
            return key;

        } catch (Exception e) {
            throw new RuntimeException("S3 upload failed", e);
        }
    }

    private void pushToKafka(String s3Key, Long videoId, int resolution) {
        try {
            VideoSplitRequest req = new VideoSplitRequest();
            req.setVideoId(videoId);
            req.setS3Key(s3Key);
            req.setBucketName("newtube-videos");
            req.setResolution(resolution);
            req.setCreatedAt(LocalDateTime.now());

            kafkaTemplate.send("video-split-topic", videoId.toString(), objectMapper.writeValueAsString(req));

        } catch (Exception e) {
            throw new RuntimeException("Kafka failed", e);
        }
    }

    public Boolean processVideo(String s3Key, Long videoId) {
        videoClient.uploadProgressStatus(videoId, new VideoProgressUpdate(20));

        String inputStr = downloadFile(s3Key, videoId);
        Path inputPath = Paths.get(inputStr);
        Path inputDir = inputPath.getParent();

        Map<String, String> meta = extractMetadata(inputStr);
        if (meta == null || meta.get("height") == null) {
            cleanup(inputDir);
            return false;
        }

        int srcHeight = Integer.parseInt(meta.get("height").trim());
        List<Integer> resList = Arrays.stream(new int[]{1080, 720, 360})
                .filter(r -> r <= srcHeight)
                .boxed()
                .collect(Collectors.toList());

        AtomicInteger done = new AtomicInteger(0);
        boolean success = false;

        // Sequential encoding to avoid resource overload
        for (int res : resList) {
            try {
                Path encodedPath = encodeToMp4(inputStr, res, videoId);
                Path outputDir = encodedPath.getParent();

                String uploadKey = uploadToS3(encodedPath, videoId, res);
                if (uploadKey != null) {
                    pushToKafka(uploadKey, videoId, res);
                    success = true;
                }

                int count = done.incrementAndGet();
                int prog = 20 + (int) (60.0 * count / resList.size());
                videoClient.uploadProgressStatus(videoId, new VideoProgressUpdate(prog));

                cleanup(outputDir);  // Cleanup immediately

            } catch (Exception e) {
                System.err.println("Failed res " + res + ": " + e.getMessage());
            }
        }

        videoClient.uploadProgressStatus(videoId, new VideoProgressUpdate(80));

        cleanup(inputDir);
        return success;
    }

    private void cleanupFile(Path path) {
        try { if (path != null) Files.deleteIfExists(path); } catch (IOException ignored) {}
    }

    private void cleanup(Path dir) {
        if (dir == null) return;
        try {
            Files.walk(dir)
                    .sorted(Comparator.reverseOrder())
                    .forEach(this::cleanupFile);
        } catch (IOException ignored) {}
    }
}