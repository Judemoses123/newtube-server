package gatewayMicroservice.gatewayMicroservice;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;

@SpringBootApplication
@EnableDiscoveryClient
public class GatewayMicroserviceApplication implements CommandLineRunner {

	public static void main(String[] args) {
		SpringApplication.run(GatewayMicroserviceApplication.class, args);
	}

	@Override
	public void run(String... args) throws Exception{
        System.out.println("Gateway Microservice is running");
    }

	@Bean
	WebClient webClient(){
		return WebClient.builder().build();
	}

	@RestController
    static class TestController {

		@GetMapping("/test")
		public String test() {
			return "Gateway Microservice is running";
		}
	}
}
