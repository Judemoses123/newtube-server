package com.splitterMicroservice.splitterMicroservice.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitterMicroservice.splitterMicroservice.dto.VideoSplitRequest;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
public class KafkaService {

    ObjectMapper objectMapper;
    SplitterService splitterService;

    public KafkaService(ObjectMapper objectMapper, SplitterService splitterService) {
        this.objectMapper = objectMapper;
        this.splitterService = splitterService;
    }

    @KafkaListener(topics = "video-split-topic", groupId = "video-split-group")
    public void listen(ConsumerRecord<String, String> consumerRecord) throws IOException {
        VideoSplitRequest request = objectMapper.readValue(consumerRecord.value(), VideoSplitRequest.class);
        splitterService.processResolution(request.getS3Key(), request.getVideoId(), request.getResolution());
        System.out.println("Video Received " + request.getVideoId());
    }
}
