package com.isoftstone.gateway.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isoftstone.common.api.Result;
import com.isoftstone.common.security.AuthUser;
import com.isoftstone.common.security.JwtUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthFilter implements GlobalFilter, Ordered {

    private static final List<String> WHITELIST = List.of(
            "/api/auth/login",
            "/actuator/health",
            "/actuator/info"
    );

    private final JwtUtils jwtUtils;
    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        ServerHttpResponse response = exchange.getResponse();
        response.getHeaders().set("X-Gateway-Instance", "8081");

        // Never block CORS preflight.
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange);
        }
        if (isWhitelisted(path)) {
            return chain.filter(exchange);
        }

        String authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            log.warn("Gateway rejected unauthenticated request {} {}", request.getMethod(), path);
            return unauthorized(response, "Missing or malformed Authorization header. Expected: Bearer <token>");
        }

        try {
            AuthUser user = jwtUtils.parse(authorization.substring(7).trim());
            String requestId = UUID.randomUUID().toString().substring(0, 8);
            ServerHttpRequest mutated = request.mutate()
                    .headers(headers -> {
                        headers.remove("X-User-Name");
                        headers.remove("X-User-Role");
                        headers.remove("X-User-Depot");
                        headers.remove("X-Gateway-Request-Id");
                        headers.set("X-User-Name", user.getUsername());
                        headers.set("X-User-Role", user.getRole());
                        headers.set("X-User-Depot", user.getDepot());
                        headers.set("X-Gateway-Request-Id", requestId);
                    })
                    .build();
            response.getHeaders().set("X-Gateway-Request-Id", requestId);
            log.info("Gateway authorized {} {} as {} [{}]", request.getMethod(), path, user.getUsername(), requestId);
            return chain.filter(exchange.mutate().request(mutated).build());
        } catch (Exception ex) {
            log.warn("Gateway rejected invalid JWT for {}: {}", path, ex.getMessage());
            return unauthorized(response, "Invalid or expired JWT: " + ex.getMessage());
        }
    }

    private boolean isWhitelisted(String path) {
        return WHITELIST.stream().anyMatch(path::startsWith);
    }

    private Mono<Void> unauthorized(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(Result.error(401, message));
        } catch (JsonProcessingException ex) {
            body = ("{\"code\":401,\"message\":\"" + message + "\"}").getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = response.bufferFactory().wrap(body);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
