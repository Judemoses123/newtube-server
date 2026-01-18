package gatewayMicroservice.gatewayMicroservice.configuration;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayRoutesConfig {

    @Bean
    public RouteLocator customRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                // User Service (for login/signup)
                .route("user-service", r -> r.path("/api/auth/**")
                        .filters(f -> f.stripPrefix(2))
                        .uri("lb://USER-SERVICE"))
                // Upload Service
                .route("upload-service", r -> r.path("/api/upload/**")
                        .filters(f -> f.stripPrefix(2))
                        .uri("lb://UPLOAD-SERVICE"))
                // Video Service
                .route("video-service", r -> r.path("/api/videos/**")
                        .filters(f -> f.stripPrefix(2))
                        .uri("lb://VIDEO-SERVICE"))
                .route("watch-service", r -> r.path("/api/watch/**")
                        .filters(f -> f.stripPrefix(2))
                        .uri("lb://WATCH-SERVICE"))
                .route("recommendation-service", r -> r.path("/api/recommendations/**")
                        .filters(f -> f.stripPrefix(2))
                        .uri("lb://RECOMMENDATION-SERVICE"))
                .build();
    }
}
