package com.videoMicroservice.videoMicroservice;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.retry.annotation.EnableRetry;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@EnableDiscoveryClient
@EnableRetry
public class VideoMicroserviceApplication implements CommandLineRunner {

	public static void main(String[] args) {
		SpringApplication.run(VideoMicroserviceApplication.class, args);
	}
    @Override
    public void run(String... args) throws Exception {
        System.out.println("Video Microservice is running");
    }

}
