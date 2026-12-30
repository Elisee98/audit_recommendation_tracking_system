package com.rra.report.config;

import java.time.Duration;

import com.rra.common.http.CorrelationIdRequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * Shared outbound HTTP client for the audit-service data pull.
 *
 * <p>The dashboard/export path downloads the full recommendation set, so a hung
 * audit-service must fail fast rather than pin the request thread. Connect/read
 * timeouts are externalised for per-environment tuning.
 */
@Configuration
public class AppConfig {

    @Bean
    @LoadBalanced
    public RestTemplate restTemplate(RestTemplateBuilder builder,
                                     @Value("${http.client.connect-timeout-ms:3000}") long connectTimeoutMs,
                                     @Value("${http.client.read-timeout-ms:5000}") long readTimeoutMs) {
        return builder
                .setConnectTimeout(Duration.ofMillis(connectTimeoutMs))
                .setReadTimeout(Duration.ofMillis(readTimeoutMs))
                .additionalInterceptors(new CorrelationIdRequestInterceptor())
                .build();
    }
}