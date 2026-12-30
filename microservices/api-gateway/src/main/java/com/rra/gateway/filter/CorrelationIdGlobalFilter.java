package com.rra.gateway.filter;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/**
 * Single entry point for every request: creates or propagates a correlation id,
 * makes sure downstream services receive it, and emits structured access logs.
 */
@Component
public class CorrelationIdGlobalFilter implements GlobalFilter, Ordered {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdGlobalFilter.class);

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String inbound = exchange.getRequest().getHeaders().getFirst(CORRELATION_ID_HEADER);
        String correlationId = (inbound == null || inbound.isBlank())
                ? UUID.randomUUID().toString() : inbound;

        String method = exchange.getRequest().getMethod().name();
        String path = exchange.getRequest().getURI().getPath();

        MDC.put("correlationId", correlationId);
        MDC.put("httpMethod", method);
        MDC.put("requestPath", path);
        log.info("gateway.request started");
        MDC.remove("correlationId");
        MDC.remove("httpMethod");
        MDC.remove("requestPath");

        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header(CORRELATION_ID_HEADER, correlationId)
                .build();
        ServerWebExchange mutatedExchange = exchange.mutate().request(mutatedRequest).build();
        if (!mutatedExchange.getResponse().getHeaders().containsKey(CORRELATION_ID_HEADER)) {
            mutatedExchange.getResponse().getHeaders().set(CORRELATION_ID_HEADER, correlationId);
        }

        // Echo the correlation id on the response. Response headers become read-only once
        // the response is committed, and Reactor Netty commits them eagerly on the error
        // path too, so writing the header directly there threw ReadOnlyHttpHeaders.set
        // ("Operator called default onErrorDropped") and masked the real gateway error.
        // Deferring the write until beforeCommit keeps it safe on both success and error.
        mutatedExchange.getResponse().beforeCommit(() -> {
            if (!mutatedExchange.getResponse().getHeaders().containsKey(CORRELATION_ID_HEADER)) {
                mutatedExchange.getResponse().getHeaders().set(CORRELATION_ID_HEADER, correlationId);
            }
            return Mono.empty();
        });

        long startNanos = System.nanoTime();
        return chain.filter(mutatedExchange).doFinally(signal -> {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
            int status = mutatedExchange.getResponse().getStatusCode() != null
                    ? mutatedExchange.getResponse().getStatusCode().value() : 0;
            org.slf4j.MDC.clear();
            log.info("gateway.request completed status={} method={} path={} correlationId={} durationMs={}",
                    status, method, path, correlationId, durationMs);
        });
    }
}
