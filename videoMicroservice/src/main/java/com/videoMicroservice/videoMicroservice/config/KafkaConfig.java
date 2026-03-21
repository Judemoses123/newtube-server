package com.videoMicroservice.videoMicroservice.config;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Value("${kafka.topic.video-encode}")
    private String videoEncodeTopic;  // optional - can be used elsewhere

    @Bean
    public ProducerFactory<String, String> producerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        configProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);

        // Reliability settings (strongly recommended for producers)
        configProps.put(ProducerConfig.ACKS_CONFIG, "all");                    // Wait for all replicas
        configProps.put(ProducerConfig.RETRIES_CONFIG, 5);                     // Retry on transient failures
        configProps.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 30000);      // 30s timeout
        configProps.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 120000);    // Total delivery timeout
        configProps.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 1); // Preserve order

        // Performance / size settings (from your original)
        configProps.put(ProducerConfig.MAX_REQUEST_SIZE_CONFIG, 104857600);    // 100MB
        configProps.put(ProducerConfig.BUFFER_MEMORY_CONFIG, 104857600);       // 100MB buffer

        // Serializers
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        return new DefaultKafkaProducerFactory<>(configProps);
    }

    @Bean
    public KafkaTemplate<String, String> kafkaTemplate(ProducerFactory<String, String> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }
}