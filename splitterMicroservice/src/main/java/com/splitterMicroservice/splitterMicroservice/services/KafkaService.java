package com.splitterMicroservice.splitterMicroservice.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitterMicroservice.splitterMicroservice.client.VideoClient;
import com.splitterMicroservice.splitterMicroservice.dto.VideoSplitRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

@Service
public class KafkaService {

    private static final Logger log = LoggerFactory.getLogger(KafkaService.class);

    private final ObjectMapper objectMapper;
    private final SplitterService splitterService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final VideoClient videoClient;

    public KafkaService(
            ObjectMapper objectMapper,
            SplitterService splitterService,
            KafkaTemplate<String, String> kafkaTemplate,
            VideoClient videoClient
    ) {
        this.objectMapper = objectMapper;
        this.splitterService = splitterService;
        this.kafkaTemplate = kafkaTemplate;
        this.videoClient = videoClient;
    }

    @KafkaListener(
            topics = "video-split-topic",
            groupId = "video-split-group",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void listen(
            @Payload String message,
            Acknowledgment acknowledgment,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        final int MAX_ATTEMPTS = 4;
        Exception lastException = null;
        VideoSplitRequest request = null;

        // Parse once — reuse across retries
        try {
            request = objectMapper.readValue(message, VideoSplitRequest.class);
        } catch (Exception e) {
            lastException = e;
            log.error("Failed to parse message at offset {}: {}", offset, e.getMessage());
        }

        if (request == null) {
            sendToDlq(message, "unknown", "Message parsing failed early", MAX_ATTEMPTS);
            acknowledgment.acknowledge();
            return;
        }

        boolean success = false;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                splitterService.processResolution(
                        request.getS3Key(),
                        request.getVideoId(),
                        request.getResolution()
                );

                log.info("Video received and processed: {}", request.getVideoId());
                acknowledgment.acknowledge();
                success = true;
                break;

            } catch (Exception e) {
                lastException = e;
                log.error("Attempt {}/{} failed for video {} (offset {}): {}",
                        attempt, MAX_ATTEMPTS, request.getVideoId(), offset, e.getMessage());

                if (attempt < MAX_ATTEMPTS) {
                    try {
                        Thread.sleep(2000L * attempt); // 2s → 4s → 6s backoff
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        log.error("Retry sleep interrupted");
                        break;
                    }
                }
            }
        }

        if (!success) {
            String errorMsg = (lastException != null) ? lastException.getMessage() : "Unknown error";
            sendToDlq(message, request.getVideoId().toString(), errorMsg, MAX_ATTEMPTS);
        }

        acknowledgment.acknowledge(); // Always ack to prevent redelivery loop
    }

    private void sendToDlq(String originalMessage, String videoId, String error, int attempts) {
        String dlqPayload = String.format(
                "{\"videoId\": \"%s\", \"originalMessage\": %s, \"error\": \"%s\", \"timestamp\": \"%s\", \"attempts\": %d}",
                videoId,
                originalMessage,
                error.replace("\"", "\\\""),
                System.currentTimeMillis(),
                attempts
        );

        kafkaTemplate.send("video-split-dlq", videoId, dlqPayload);
        log.error("All retries failed for video {} → sent to video-split-dlq", videoId);

        try {
            Long vId = Long.valueOf(videoId);
            if (!"unknown".equals(videoId)) {
                videoClient.markVideoFailed(vId);
                log.info("Notified VideoService that video {} failed", vId);
            }
        } catch (Exception e) {
            log.error("Failed to notify VideoService of video failure for {}: {}", videoId, e.getMessage());
        }
    }

    @KafkaListener(
            topics = "video-split-dlq",
            groupId = "video-split-dlt-group"
    )
    public void dltListener(
            @Payload String message,
            Acknowledgment ack
    ) {
        log.error("Dead letter received (splitter): {}", message);
        ack.acknowledge();
    }
}
