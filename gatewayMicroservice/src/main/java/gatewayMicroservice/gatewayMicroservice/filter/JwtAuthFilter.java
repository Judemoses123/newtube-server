package gatewayMicroservice.gatewayMicroservice.filter;

import gatewayMicroservice.gatewayMicroservice.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private final JwtUtil jwtUtil;

    public JwtAuthFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

        String path = exchange.getRequest().getURI().getPath();

        // Skip login/signup routes
        if (path.contains("/auth/login") || path.contains("/auth/signup")) {
            return chain.filter(exchange);
        }


        String token = null;
        if (exchange.getRequest().getCookies().containsKey("token")) {
            token = exchange.getRequest().getCookies().getFirst("token").getValue();
        }

        if (token == null || token.isEmpty()) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        Claims claims = jwtUtil.validateToken(token);
        System.out.println("Claims");
        System.out.println(claims);
        if (claims == null) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        String userId = String.valueOf(claims.get("userId"));
        String email = claims.get("emailId", String.class);

        var mutatedRequest = exchange.getRequest().mutate()
                .header("Authorization", "Bearer " + token) // Forward token as header
                .header("X-User-Id", userId)
                .header("X-User-Email", email)
                .build();

        var mutatedExchange = exchange.mutate().request(mutatedRequest).build();

        return chain.filter(mutatedExchange);
    }
    @Override
    public int getOrder() {
        return -1;
    }
}
