package com.videoMicroservice.videoMicroservice.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.videoMicroservice.videoMicroservice.dto.VideoEncodingRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

@Service
public class KafkaService {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String videoEncodeTopic;

    public KafkaService(
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${kafka.topic.video-encode}") String videoEncodeTopic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.videoEncodeTopic = videoEncodeTopic;
    }

    @Retryable(
            value = {Exception.class},
            maxAttempts = 5,
            backoff = @Backoff(delay = 1000, multiplier = 2)
    )
    public void pushToVideoEncoderQueue(VideoEncodingRequest request) {
        try {
            String json = objectMapper.writeValueAsString(request);
            String key = String.valueOf(request.getVideoId());

            // Modern: CompletableFuture (replaces ListenableFuture)
            CompletableFuture<SendResult<String, String>> future =
                    kafkaTemplate.send(videoEncodeTopic, key, json);

            // Block and wait for result (synchronous for logging + error handling)
            SendResult<String, String> result = future.get();  // throws ExecutionException if failed

            System.out.printf(
                    "Video [%d] pushed to Kafka topic [%s] at offset %d%n",
                    request.getVideoId(),
                    result.getRecordMetadata().topic(),
                    result.getRecordMetadata().offset()
            );

        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize VideoEncodingRequest", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // Restore interrupted status
            throw new RuntimeException("Interrupted while sending to Kafka", e);
        } catch (ExecutionException e) {
            throw new RuntimeException("Kafka send failed after retries", e.getCause());
        } catch (Exception e) {
            throw new RuntimeException("Unexpected error sending to Kafka", e);
        }
    }
}