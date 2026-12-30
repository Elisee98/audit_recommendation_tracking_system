package com.rra.gateway.filter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/**
 * Applies a baseline set of security response headers at the single edge.
 *
 * <p>Every response that leaves the gateway (success or error) carries these
 * headers, so individual services do not each have to remember to set them. The
 * headers are conservative defaults that do not change API semantics:
 * <ul>
 *   <li>{@code X-Content-Type-Options: nosniff} — block MIME sniffing.</li>
 *   <li>{@code X-Frame-Options: DENY} — disallow framing of API responses.</li>
 *   <li>{@code Referrer-Policy: no-referrer} — never leak the URL cross-origin.</li>
 *   <li>{@code Content-Security-Policy: default-src 'none'; frame-ancestors 'none'} —
 *       an API-only policy (the SPA is served by its own nginx).</li>
 * </ul>
 * HSTS is opt-in via {@code gateway.security.hsts-enabled} because it must only be
 * switched on behind TLS termination.
 */
@Component
public class SecurityHeadersGlobalFilter implements GlobalFilter, Ordered {

    private final boolean hstsEnabled;

    public SecurityHeadersGlobalFilter(@Value("${gateway.security.hsts-enabled:false}") boolean hstsEnabled) {
        this.hstsEnabled = hstsEnabled;
    }

    @Override
    public int getOrder() {
        // Run just after the correlation-id filter, before routing.
        return Ordered.HIGHEST_PRECEDENCE + 2;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpResponse response = exchange.getResponse();
        response.beforeCommit(() -> {
            var headers = response.getHeaders();
            setIfAbsent(headers, "X-Content-Type-Options", "nosniff");
            setIfAbsent(headers, "X-Frame-Options", "DENY");
            setIfAbsent(headers, "Referrer-Policy", "no-referrer");
            setIfAbsent(headers, "Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'");
            if (hstsEnabled) {
                setIfAbsent(headers, "Strict-Transport-Security", "max-age=31536000; includeSubDomains");
            }
            return Mono.empty();
        });
        return chain.filter(exchange);
    }

    /** Never clobber a header a downstream service intentionally set. */
    private void setIfAbsent(org.springframework.http.HttpHeaders headers, String name, String value) {
        if (!headers.containsKey(name)) {
            headers.set(name, value);
        }
    }
}