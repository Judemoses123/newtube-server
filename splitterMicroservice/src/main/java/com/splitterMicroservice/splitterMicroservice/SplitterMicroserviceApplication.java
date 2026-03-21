package com.splitterMicroservice.splitterMicroservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.Properties;

@SpringBootApplication
@EnableFeignClients
@EnableRetry
public class SplitterMicroserviceApplication implements CommandLineRunner {

	public static void main(String[] args) {
		SpringApplication.run(SplitterMicroserviceApplication.class, args);
	}

	@Override
	public void run(String... args) throws Exception{
		System.out.println("Splitter Microservice is running");
	}

	@RestController
    static class TestController {

		@GetMapping("/test")
		public String test() {
			return "Splitter Microservice is running";
		}
	}
}
