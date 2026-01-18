package com.encoderMicroservice.encoderMicroservice.config;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Properties;

@Configuration
public class KafkaConfig {
    @Bean
    KafkaProducer<String, String> kafkaProducer(){
        Properties prop = new Properties();
        prop.put("bootstrap.servers", "172.23.75.250:9092");
        prop.put("group.id", "video");
        prop.put("key.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        prop.put("value.serializer", "org.apache.kafka.common.serialization.StringSerializer");
        prop.put("max.request.size", 104857600);
        prop.put("buffer.memory", 104857600);

        return new KafkaProducer<>(prop);
    }
}
