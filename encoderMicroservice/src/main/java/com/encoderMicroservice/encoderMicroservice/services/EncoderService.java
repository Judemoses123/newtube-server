package com.encoderMicroservice.encoderMicroservice.services;

import com.encoderMicroservice.encoderMicroservice.client.VideoClient;
import com.encoderMicroservice.encoderMicroservice.dto.VideoProgressUpdate;
import com.encoderMicroservice.encoderMicroservice.dto.VideoResolutionDto;
import com.encoderMicroservice.encoderMicroservice.dto.VideoSplitRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import software.amazon.awssdk.core.sync.ResponseTransformer;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.*;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.Future;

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

    public void sendChunksToKafka(Path outputDir, int videoId, int resolution, Map<String, String> metaData) throws IOException {
        try {
            System.out.println(videoId + " " + resolution);
            File[] chunkFiles = outputDir.toFile().listFiles((dir, name) -> name.endsWith(".ts"));
            int chunkId = 0;
            if (chunkFiles != null) {

                while (chunkId < chunkFiles.length) {
                    Path path = outputDir.resolve(String.format("video_%d_chunk_%03d.ts", videoId, chunkId));
                    System.out.println(path.toString());
                    System.out.println(Files.exists(path));
                    chunkId++;
                    byte[] videoBytes = Files.readAllBytes(path);
                    String duration = metaData.get("duration");
                    int width = Integer.parseInt(metaData.get("width"));
                    int height = Integer.parseInt(metaData.get("height"));

                }
            }
            File[] m3u8File = outputDir.toFile().listFiles((dir, name) -> name.endsWith(".m3u8"));
            System.out.println(m3u8File.length);
            if (m3u8File.length == 1) {
                File videoFile = m3u8File[0];

                MultiValueMap<String, Object> formData = new LinkedMultiValueMap<>();
                formData.add("videoId", videoId);
                formData.add("videoFile", new FileSystemResource(videoFile));
                formData.add("resolution", resolution);

            }

        } catch (Exception e) {
            System.out.println("Error sending chunks to Kafka: " + e.getMessage());
        }
    }

    public String downloadFile(String s3Key, Long videoId) {
        try {
            // Use system temp directory (resolves to C:\Users\<user>\AppData\Local\Temp on Windows)
            Path baseDir = Paths.get(System.getProperty("java.io.tmpdir"), "encoder", "downloads");
            Files.createDirectories(baseDir);

            // Create unique file name (based on video ID + timestamp)
            String fileName = String.format("input_%d.mp4", videoId);
            Path localFilePath = baseDir.resolve(fileName);

            // Build S3 request
            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket("newtube-videos")
                    .key(s3Key)
                    .build();

            // Download file
            s3Client.getObject(getObjectRequest, ResponseTransformer.toFile(localFilePath));

            System.out.println("✅ File downloaded: " + localFilePath.toAbsolutePath());
            return localFilePath.toString();

        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("❌ Failed to download file from S3: " + e.getMessage(), e);
        }
    }

    public Map<String, String> extractMetadata(String videoFilePath) {
        Map<String, String> metadata = new HashMap<>();
        try {
            ProcessBuilder processBuilder = new ProcessBuilder(
                    "ffprobe",
                    "-v", "error",
                    "-select_streams", "v:0",
                    "-show_entries", "stream=width,height,duration",
                    "-of", "default=noprint_wrappers=1:nokey=1",
                    videoFilePath
            );
            Process process = processBuilder.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                metadata.put("width", reader.readLine());
                metadata.put("height", reader.readLine());
                metadata.put("duration", reader.readLine());
            }
            return metadata;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public Path encodeToMp4(Path inputFile, int resolution, Long videoId) {
        try {
            Path outputDir = Paths.get(System.getProperty("java.io.tmpdir"), "encoder", videoId.toString());
            Files.createDirectories(outputDir);

            Path outputFile = outputDir.resolve("output_" + resolution + "p.mp4");

            ProcessBuilder processBuilder = new ProcessBuilder(
                    "ffmpeg",
                    "-y",
                    "-i", inputFile.toString(),
                    "-vf", "scale=-2:" + resolution,   // -2 = keep aspect ratio, never upscale
                    "-c:v", "libx264",
                    "-preset", "veryfast",
                    "-crf", "23",
                    "-c:a", "aac",
                    "-b:a", "128k",
                    outputFile.toString()
            );

            // Capture output for debugging instead of inheritIO()
            processBuilder.redirectErrorStream(true);
            Process process = processBuilder.start();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println("[ffmpeg " + resolution + "p] " + line);
                }
            }

            int exitCode = process.waitFor();

            if (exitCode == 0 && Files.exists(outputFile) && Files.size(outputFile) > 0) {
                System.out.println("✅ Encoded " + resolution + "p successfully: " + outputFile);
                return outputFile;
            } else {
                System.err.println("❌ ffmpeg exited with code " + exitCode + " for " + resolution + "p");
                return null;
            }

        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String uploadToS3(Path localPath, Long videoId, int resolution) {
        String bucketName = "newtube-videos";
        String key = String.format("videos/%d/encoded/%dp/output.mp4", videoId, resolution);

        try {
            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .contentType("video/mp4")
                    .build();

            s3Client.putObject(putObjectRequest, localPath);
            System.out.println("Uploaded to S3: " + key);
            return key;

        } catch (Exception e) {
            System.err.println("Failed to upload to S3: " + e.getMessage());
            return null;
        }
    }

    public void pushToKafka(String s3Key, Long videoId, int resolution) {
        String topicName = "video-split-topic";
        String bucketName = "newtube-videos";

        try {
            // Build DTO
            VideoSplitRequest splitRequest = VideoSplitRequest.builder()
                    .videoId(videoId)
                    .s3Key(s3Key)
                    .bucketName(bucketName)
                    .resolution(resolution)
                    .createdAt(java.time.LocalDateTime.now())
                    .build();

            // Convert to JSON
            String json = objectMapper.writeValueAsString(splitRequest);

            kafkaTemplate.send(topicName, String.valueOf(videoId), json)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            System.err.println("❌ Kafka send failed: " + ex.getMessage());
                        } else {
                            System.out.println("📦 Pushed to Kafka topic " + topicName +
                                    " offset " + result.getRecordMetadata().offset());
                        }
                    });


        } catch (Exception e) {
            System.err.printf("❌ Failed to push video [%d] to Kafka for splitter: %s%n", videoId, e.getMessage());
            e.printStackTrace();
        }
    }

    public Boolean processVideo(String s3Key, Long videoId) {
        System.out.println("🎬 Encoder received video " + videoId + " → Setting progress 20%");
        videoClient.uploadProgressStatus(videoId, new VideoProgressUpdate(20));

        String localPath = downloadFile(s3Key, videoId);
        if (localPath == null) return false;

        Path sourcePath = Path.of(localPath);
        Map<String, String> metaData = extractMetadata(localPath);

        if (metaData == null || metaData.get("height") == null) {
            System.err.println("❌ Failed to extract metadata");
            return false;
        }

        int sourceHeight = (int) Double.parseDouble(metaData.get("height").trim());
        int[] possibleResolutions = {1080, 720, 360};

        // Only encode resolutions <= source height
        List<Integer> targetResolutions = Arrays.stream(possibleResolutions)
                .filter(res -> res <= sourceHeight)
                .boxed()
                .toList();

        System.out.println("📏 Source height: " + sourceHeight + "p → Encoding resolutions: " + targetResolutions);

        try {
            for (int i = 0; i < targetResolutions.size(); i++) {
                int resolution = targetResolutions.get(i);

                // Calculate smooth progress (20% → 80%)
                int currentPercentage = 20 + (int) ((i + 1) * (60.0 / targetResolutions.size()));

                System.out.println("🎞️ Encoding " + resolution + "p...");

                Path localEncodedPath = encodeToMp4(sourcePath, resolution, videoId);

                if (localEncodedPath == null) {
                    System.err.println("⚠️ Skipping " + resolution + "p - encoding failed");
                    continue;   // ← Important: don't crash the whole process
                }

                String s3UploadKey = uploadToS3(localEncodedPath, videoId, resolution);

                if (s3UploadKey != null) {
                    pushToKafka(s3UploadKey, videoId, resolution);
                    System.out.println("✅ " + resolution + "p done → Setting progress " + currentPercentage + "%");
                    videoClient.uploadProgressStatus(videoId, new VideoProgressUpdate(currentPercentage));
                }

                // Clean up encoded file
                Files.deleteIfExists(localEncodedPath);
            }

            System.out.println("🏁 Encoding finished → Setting progress 80%");
            videoClient.uploadProgressStatus(videoId, new VideoProgressUpdate(80));

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            try {
                Files.deleteIfExists(sourcePath);
            } catch (IOException ignored) {
            }
        }

        return true;
    }

}