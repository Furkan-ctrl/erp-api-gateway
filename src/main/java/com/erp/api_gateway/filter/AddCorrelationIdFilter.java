package com.erp.api_gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Slf4j
public class AddCorrelationIdFilter extends
        AbstractGatewayFilterFactory<AddCorrelationIdFilter.Config> {

    private static final String CORRELATION_HEADER = "X-Correlation-Id";

    public AddCorrelationIdFilter() {
        super(Config.class);
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();

            String correlationId = request.getHeaders()
                    .getFirst(CORRELATION_HEADER);

            if (correlationId == null || correlationId.isBlank()) {
                correlationId = UUID.randomUUID().toString();
            }

            log.debug("[Gateway] correlationId={} method={} path={}",
                    correlationId,
                    request.getMethod(),
                    request.getPath());

            ServerHttpRequest mutatedRequest = request.mutate()
                    .header(CORRELATION_HEADER, correlationId)
                    .build();

            exchange.getResponse().getHeaders()
                    .add(CORRELATION_HEADER, correlationId);

            return chain.filter(
                    exchange.mutate().request(mutatedRequest).build());
        };
    }

    public static class Config {}
}
