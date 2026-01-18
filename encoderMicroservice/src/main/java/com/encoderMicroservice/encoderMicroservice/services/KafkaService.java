package com.encoderMicroservice.encoderMicroservice.services;

import com.encoderMicroservice.encoderMicroservice.dto.VideoEncodingRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
public class KafkaService {

    ObjectMapper objectMapper;
    EncoderService encoderService;
    public KafkaService(ObjectMapper objectMapper, EncoderService encoderService) {
        this.objectMapper = objectMapper;
        this.encoderService = encoderService;
    }

    @KafkaListener(topics = "video-encode", groupId = "video-encode-group")
    public void listen(ConsumerRecord<String, String> consumerRecord) throws IOException {
        VideoEncodingRequest request = objectMapper.readValue(consumerRecord.value(), VideoEncodingRequest.class);
//        Send request for processing here
            encoderService.processVideo(request.getS3Key(), request.getVideoId());
        System.out.println("Video Received " + request.getVideoId());
    }
}
