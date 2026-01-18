package com.videoMicroservice.videoMicroservice.services;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.videoMicroservice.videoMicroservice.dto.VideoEncodingRequest;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.concurrent.Future;

@Service
public class KafkaService {

    private final KafkaProducer<String, String> kafkaProducer;
    private final ObjectMapper objectMapper;

    @Value("${kafka.topic.video-encode}")
    private String videoEncodeTopic;

    public KafkaService(KafkaProducer<String, String> kafkaProducer, ObjectMapper objectMapper) {
        this.kafkaProducer = kafkaProducer;
        this.objectMapper = objectMapper;
    }

    public void pushToVideoEncoderQueue(VideoEncodingRequest request) {
        try {
            String json = objectMapper.writeValueAsString(request);

            ProducerRecord<String, String> record = new ProducerRecord<>(
                    videoEncodeTopic,
                    String.valueOf(request.getVideoId()),
                    json
            );

            Future<RecordMetadata> future = kafkaProducer.send(record);

            RecordMetadata metadata = future.get();
            if (metadata != null) {
                System.out.printf("Video [%d] pushed to Kafka topic [%s] at offset %d%n",
                        request.getVideoId(), metadata.topic(), metadata.offset());
            }

        } catch (JsonProcessingException e) {
            throw new RuntimeException("Error serializing VideoEncodingRequest", e);
        } catch (Exception e) {
            throw new RuntimeException("Error sending video encoding request to Kafka", e);
        }
    }
}
