package com.uploadMicroservice.uploadMicroservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.context.annotation.Bean;

import java.util.Properties;


@SpringBootApplication
@EnableFeignClients
public class UploadMicroserviceApplication implements CommandLineRunner {

	public static void main(String[] args) {
		SpringApplication.run(UploadMicroserviceApplication.class, args);
	}

	@Override
	public void run(String... args) throws Exception{
		System.out.println("Upload Microservice is running");
	}


	@Bean
	KafkaProducer<String, String> kafkaProducer() {
		Properties prop = new Properties();
		prop.put("bootstrap.servers", "172.23.75.250:9092");
		prop.put("group.id", "video-split-group");
		prop.put("key.serializer", "org.apache.kafka.common.serialization.StringSerializer");
		prop.put("value.serializer", "org.apache.kafka.common.serialization.StringSerializer");
		prop.put("max.request.size", 104857600);
		prop.put("buffer.memory", 104857600);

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
