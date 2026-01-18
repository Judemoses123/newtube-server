package com.watchService.watchService;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class WatchServiceApplication implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(WatchServiceApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        System.out.println("Watch Microservice is running");
    }
}
