package com.videoMicroservice.videoMicroservice.config;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;

import java.util.Properties;

@Configuration
public class KafkaConfig {

    @Value("${kafka.group.video-encode}")
    private String videoEncodeGroup;

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;


    @Bean
    KafkaProducer<String, String> kafkaProducer() {
        Properties prop = new Properties();
        prop.put("bootstrap.servers", bootstrapServers);
        prop.put("group.id", videoEncodeGroup);
        prop.put("key.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        prop.put("value.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        prop.put("max.request.size", 104857600);
        prop.put("buffer.memory", 104857600);

        return new KafkaProducer<>(prop);
    }
}
