package com.encoderMicroservice.encoderMicroservice.services;

import com.encoderMicroservice.encoderMicroservice.dto.VideoEncodingRequest;
import com.encoderMicroservice.encoderMicroservice.client.VideoClient;
import com.fasterxml.jackson.databind.ObjectMapper;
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
    private final EncoderService encoderService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final VideoClient videoClient;

    public KafkaService(
            ObjectMapper objectMapper,
            EncoderService encoderService,
            KafkaTemplate<String, String> kafkaTemplate,
            VideoClient videoClient
    ) {
        this.objectMapper = objectMapper;
        this.encoderService = encoderService;
        this.kafkaTemplate = kafkaTemplate;
        this.videoClient = videoClient;
    }

    public void sendToEncodeTopic(String key, String payload) {
        kafkaTemplate.send("video-split-topic", key, payload);
    }

    @KafkaListener(
            topics = "video-encode-topic",
            groupId = "video-encode-group"
    )
    public void listen(
            @Payload String message,
            Acknowledgment acknowledgment,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        final int MAX_ATTEMPTS = 4;
        Exception lastException = null;
        VideoEncodingRequest request = null;

        // Try to parse once — reuse across retries
        try {
            request = objectMapper.readValue(message, VideoEncodingRequest.class);
        } catch (Exception e) {
            lastException = e;
            log.error("Failed to parse message at offset {}: {}", offset, e.getMessage());
            // Skip retries if parsing fails — go straight to DLQ
        }

        if (request == null) {
            sendToDlq(message, "unknown", "Message parsing failed early", MAX_ATTEMPTS);
            acknowledgment.acknowledge();
            return;
        }

        boolean success = false;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                boolean successLocal = encoderService.processVideo(request.getS3Key(), request.getVideoId());
                if (!successLocal) {
                    throw new RuntimeException("Encoding partially or fully failed according to EncoderService");
                }
                acknowledgment.acknowledge();
                success = true;
                break;

            } catch (Exception e) {
                lastException = e;
                log.error("Attempt {}/{} failed for video {} (offset {}): {}",
                        attempt, MAX_ATTEMPTS, request.getVideoId(), offset, e.getMessage());

                if (attempt < MAX_ATTEMPTS) {
                    try {
                        // Exponential backoff: 2s, 4s, 6s...
                        Thread.sleep(2000L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        log.error("Retry interrupted");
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

        kafkaTemplate.send("video-encode-dlq", videoId, dlqPayload);
        log.error("All retries failed for video {} → sent to video-encode-dlq", videoId);
        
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

    @KafkaListener(topics = "video-encode-dlq", groupId = "video-encode-dlt-group")
    public void dltListener(
            @Payload String message,
            Acknowledgment ack
    ) {
        log.error("Dead letter received (encoder): {}", message);
        // TODO: Add alerting, logging to file/DB, or reprocessing logic here
        ack.acknowledge();
    }
}
