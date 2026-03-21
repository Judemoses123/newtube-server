package com.uploadMicroservice.uploadMicroservice;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Properties;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableFeignClients
@EnableRetry
@EnableScheduling
public class UploadMicroserviceApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(UploadMicroserviceApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        System.out.println("Upload Microservice is running and ready for Kafka traffic");
    }

    @Bean
    public KafkaProducer<String, String> kafkaProducer() {
        // Pull from .env (KAFKA_BOOTSTRAP_SERVERS) or default to internal docker name
        String bootstrapServers = System.getenv("KAFKA_BOOTSTRAP_SERVERS");
        if (bootstrapServers == null || bootstrapServers.isEmpty()) {
            bootstrapServers = "kafka:9092";
        }

        Properties prop = new Properties();
        prop.put("bootstrap.servers", bootstrapServers);
        prop.put("group.id", "video-split-group");
        prop.put("key.serializer", StringSerializer.class.getName());
        prop.put("value.serializer", StringSerializer.class.getName());
        
        // Reliability settings for large video files
        prop.put("max.request.size", 104857600); // 100MB
        prop.put("buffer.memory", 104857600);    // 100MB
        prop.put("retries", 3);
        prop.put("acks", "all");

        return new KafkaProducer<>(prop);
    }

    @RestController
    class TestController {
        @GetMapping("/test")
        public String test() {
            return "Upload Microservice is running";
        }
    }
}
