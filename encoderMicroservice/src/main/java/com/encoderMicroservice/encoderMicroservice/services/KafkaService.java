package com.encoderMicroservice.encoderMicroservice.services;

import com.encoderMicroservice.encoderMicroservice.dto.VideoEncodingRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;

@Service
public class KafkaService {

    ObjectMapper objectMapper;
    EncoderService encoderService;
    private final KafkaTemplate<String, String> kafkaTemplate;

//    @Value("${kafka.topic.video-encode}")
//    private String videoEncodeTopic;
//
//    @Value("${kafka.topic.video-encode}")
//    private String videoEncodeGroup;

    public KafkaService(ObjectMapper objectMapper, EncoderService encoderService, KafkaTemplate<String, String> kafkaTemplate) {
        this.objectMapper = objectMapper;
        this.encoderService = encoderService;
        this.kafkaTemplate = kafkaTemplate;
    }

    public void sendToEncodeTopic(String key, String payload) {
        kafkaTemplate.send(
                "video-split-topic",
                key,
                payload
        );
    }

    @KafkaListener(topics = "video-encode-topic", groupId = "video-encode-group")
    public void listen(ConsumerRecord<String, String> consumerRecord) throws IOException {
        VideoEncodingRequest request = objectMapper.readValue(consumerRecord.value(), VideoEncodingRequest.class);
//        Send request for processing here
        encoderService.processVideo(request.getS3Key(), request.getVideoId());
        System.out.println("Video Received " + request.getVideoId());
    }
}
