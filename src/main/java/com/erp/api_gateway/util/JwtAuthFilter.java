package com.erp.api_gateway.util;

import com.erp.api_gateway.util.JwtUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

@Component
@Slf4j
@RequiredArgsConstructor

public class JwtAuthFilter extends
        AbstractGatewayFilterFactory<JwtAuthFilter.Config> {

    private final JwtUtil jwtUtil;

    public JwtAuthFilter() {
        super(Config.class);
        this.jwtUtil = null;

    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();

            String authHeader = request.getHeaders()
                    .getFirst(HttpHeaders.AUTHORIZATION);

            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                log.warn("[Gateway] Missing or malformed Authorization header: {}",
                        request.getPath());
                return rejectRequest(exchange,
                        HttpStatus.UNAUTHORIZED,
                        "Missing or invalid Authorization header");
            }

            String token = authHeader.substring(7);

            Claims claims;
            try {
                claims = jwtUtil.validateAndExtract(token);
            } catch (JwtException e) {
                log.warn("[Gateway] JWT validation failed for {}: {}",
                        request.getPath(), e.getMessage());
                return rejectRequest(exchange,
                        HttpStatus.UNAUTHORIZED,
                        "Invalid or expired token");
            }

            String userId = claims.getSubject();
            String email  = claims.get("email", String.class);
            String roles  = claims.get("roles", String.class);

            log.debug("[Gateway] Authenticated: userId={} roles={} path={}",
                    userId, roles, request.getPath());

            ServerHttpRequest mutatedRequest = request.mutate()
                    .header("X-User-Id",    userId)
                    .header("X-User-Email", email != null ? email : "")
                    .header("X-User-Roles", roles != null ? roles : "")
                    .headers(h -> h.remove(HttpHeaders.AUTHORIZATION))
                    .build();

            return chain.filter(
                    exchange.mutate().request(mutatedRequest).build());
        };
    }


    private Mono<Void> rejectRequest(ServerWebExchange exchange,
                                     HttpStatus status,
                                     String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String body = String.format(
                "{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\",\"message\":\"%s\"}",
                LocalDateTime.now(),
                status.value(),
                status.getReasonPhrase(),
                message
        );

        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);

        return response.writeWith(Mono.just(
                response.bufferFactory().wrap(bytes)));
    }

    public static class Config {}

}