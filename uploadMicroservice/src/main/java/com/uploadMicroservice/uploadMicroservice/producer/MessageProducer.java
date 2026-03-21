package com.uploadMicroservice.uploadMicroservice.producer;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class MessageProducer {
    @Autowired
    KafkaTemplate<String, byte[] > kafkaTemplate;

    public void sendMessage(String topic, byte[] chunk ) {
        kafkaTemplate.send(topic, chunk);
    }
}
