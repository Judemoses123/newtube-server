package gatewayMicroservice.gatewayMicroservice.filter;

import gatewayMicroservice.gatewayMicroservice.util.JwtUtil;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.function.Predicate;

@RefreshScope
@Component
public class AuthenticationFilter implements GatewayFilter {

    private final JwtUtil jwtUtil;

    public AuthenticationFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        // Whitelist only applies to routes that use this filter (currently /api/upload/**).
        // Note: user-service uses /signup, not /register — kept for backwards compatibility if routes change.
        final List<String> apiEndpoints = List.of("/api/auth/register", "/api/auth/signup", "/api/auth/login", "/eureka");

        Predicate<ServerHttpRequest> isApiSecured = r -> apiEndpoints.stream()
                .noneMatch(uri -> r.getURI().getPath().contains(uri));

        if (isApiSecured.test(request)) {
            String token = null;

            if (request.getHeaders().containsKey("Authorization")) {
                String authHeader = request.getHeaders().getOrEmpty("Authorization").get(0);
                if (authHeader != null && authHeader.startsWith("Bearer ")) {
                    token = authHeader.substring(7);
                }
            }

            if (token == null && request.getCookies().containsKey("token")) {
                HttpCookie cookie = request.getCookies().getFirst("token");
                if (cookie != null) {
                    token = cookie.getValue();
                }
            }

            if (token == null) {
                return this.onError(exchange, "Authorization header or token cookie is missing in request", HttpStatus.UNAUTHORIZED);
            }

            if (jwtUtil.isInvalid(token)) {
                return this.onError(exchange, "Authorization token is invalid", HttpStatus.UNAUTHORIZED);
            }
        }
        return chain.filter(exchange);
    }

    private Mono<Void> onError(ServerWebExchange exchange, String err, HttpStatus httpStatus) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(httpStatus);
        return response.setComplete();
    }
}
