package com.encoderMicroservice.encoderMicroservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.retry.annotation.EnableRetry;

@SpringBootApplication
@EnableFeignClients
@EnableRetry
public class EncoderMicroserviceApplication {

	public static void main(String[] args) {
		SpringApplication.run(EncoderMicroserviceApplication.class, args);
	}

}
